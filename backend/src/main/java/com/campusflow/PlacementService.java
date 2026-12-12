package com.campusflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.*;
import java.util.*;
import static com.campusflow.Db.*;

@Service
public class PlacementService {
 final Db db;final ObjectMapper json;
 PlacementService(Db db,ObjectMapper json){this.db=db;this.json=json;}
 static void require(boolean condition,String message){if(!condition)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
 static void role(Map<String,Object> user,String...roles){if(!Arrays.asList(roles).contains(s(user,"role")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"This action is not available for your role");}
 static boolean officer(Map<String,Object>user){return s(user,"role").equals("OFFICER");}
 static String scope(Map<String,Object>u){return switch(s(u,"role")){case "STUDENT"->"a.student_id=?";case "RECRUITER"->"o.owner_id=?";default->"? IS NOT NULL";};}
 public List<String> eligibility(Map<String,Object>user,Map<String,Object>job){
  List<String> reasons=new ArrayList<>();
  if(n(user,"cgpa")<n(job,"minCgpa"))reasons.add("Minimum CGPA: "+job.get("minCgpa"));
  if(n(user,"backlogs")>n(job,"maxBacklogs"))reasons.add("Maximum backlogs: "+job.get("maxBacklogs"));
  if(n(user,"graduationYear")!=n(job,"graduationYear"))reasons.add("Graduation year: "+job.get("graduationYear"));
  var departments=Arrays.stream(s(job,"departments").split(",")).map(String::trim).toList();
  if(s(user,"department").isBlank())reasons.add("Complete your academic profile");
  else if(!departments.contains("ALL")&&!departments.contains(s(user,"department")))reasons.add("Departments: "+s(job,"departments"));
  if(s(user,"resumeUrl").isBlank())reasons.add("Add a resume link to your profile");
  return reasons;
 }
 public Map<String,Object> opportunities(Map<String,Object>user,String search,String kind,String mode,boolean saved,int page){
  StringBuilder where=new StringBuilder(" WHERE 1=1");List<Object>args=new ArrayList<>();
  if(s(user,"role").equals("STUDENT")){where.append(" AND o.status='PUBLISHED' AND o.deadline>=CURRENT_DATE");}
  else if(s(user,"role").equals("RECRUITER")){where.append(" AND o.owner_id=?");args.add(user.get("id"));}
  if(!search.isBlank()){where.append(" AND (LOWER(o.title) LIKE ? ESCAPE '!' OR LOWER(o.company) LIKE ? ESCAPE '!' OR LOWER(o.skills) LIKE ? ESCAPE '!')");String q="%"+search.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_")+"%";args.addAll(List.of(q,q,q));}
  if(!kind.isBlank()){where.append(" AND o.kind=?");args.add(kind);}
  if(!mode.isBlank()){where.append(" AND o.work_mode=?");args.add(mode);}
  if(saved){where.append(" AND EXISTS(SELECT 1 FROM bookmarks b WHERE b.opportunity_id=o.id AND b.student_id=?)");args.add(user.get("id"));}
  long total=db.count("SELECT COUNT(*) FROM opportunities o"+where,args.toArray());
  args.add(12);args.add(page*12);
  var jobs=db.list("SELECT o.* FROM opportunities o"+where+" ORDER BY o.created_at DESC,o.id LIMIT ? OFFSET ?",args.toArray());
  Set<String>bookmarks=new HashSet<>();db.list("SELECT opportunity_id FROM bookmarks WHERE student_id=?",user.get("id")).forEach(r->bookmarks.add(s(r,"opportunityId")));
  Set<String>applied=new HashSet<>();db.list("SELECT opportunity_id FROM applications WHERE student_id=?",user.get("id")).forEach(r->applied.add(s(r,"opportunityId")));
  jobs.forEach(j->{j.put("saved",bookmarks.contains(s(j,"id")));j.put("applied",applied.contains(s(j,"id")));j.put("eligibility",s(user,"role").equals("STUDENT")?eligibility(user,j):List.of());});
  return Map.of("items",jobs,"total",total,"page",page,"pageSize",12);
 }
 @Transactional public Map<String,Object> profile(Map<String,Object>user,Requests.Profile p){
  role(user,"STUDENT");
  require(p.resumeUrl().isEmpty()||p.resumeUrl().matches("https://[^\\s]+"),"Resume link must use HTTPS");
  db.update("UPDATE users SET name=?,department=?,cgpa=?,graduation_year=?,backlogs=?,skills=?,bio=?,resume_url=? WHERE id=?",p.name().trim(),p.department(),p.cgpa(),p.graduationYear(),p.backlogs(),p.skills(),p.bio(),p.resumeUrl(),user.get("id"));
  return safeUser(db.one("SELECT * FROM users WHERE id=?",user.get("id")));
 }
 @Transactional public Map<String,Object> post(Map<String,Object>user,Requests.Opportunity p){
  role(user,"RECRUITER","OFFICER");
  require(Arrays.stream(p.departments().split(",")).map(String::trim).allMatch(x->Set.of("ALL","CSE","IT","ECE","EEE","MECH","CIVIL","MBA","OTHER").contains(x)),"Choose valid departments");
  String id=id();db.update("INSERT INTO opportunities(id,owner_id,title,company,location,kind,work_mode,compensation,description,skills,min_cgpa,max_backlogs,departments,graduation_year,deadline,status) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",id,user.get("id"),p.title(),officer(user)?p.company():user.get("company"),p.location(),p.kind(),p.workMode(),p.compensation(),p.description(),p.skills(),p.minCgpa(),p.maxBacklogs(),p.departments(),p.graduationYear(),p.deadline(),officer(user)?"PUBLISHED":"PENDING");
  return db.one("SELECT * FROM opportunities WHERE id=?",id);
 }
 @Transactional public void moderate(Map<String,Object>user,String id,Requests.Stage p){
  role(user,"OFFICER","RECRUITER");var job=db.one("SELECT * FROM opportunities WHERE id=? FOR UPDATE",id);
  if(!officer(user)&&!s(job,"ownerId").equals(s(user,"id")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"You cannot manage this opportunity");
  String from=s(job,"status");
  require((officer(user)&&from.equals("PENDING")&&Set.of("PUBLISHED","REJECTED").contains(p.status()))||(from.equals("PUBLISHED")&&p.status().equals("CLOSED")),"That opportunity status change is not allowed");
  db.update("UPDATE opportunities SET status=? WHERE id=?",p.status(),id);
 }
 @Transactional public void bookmark(Map<String,Object>user,String id,boolean enabled){
  role(user,"STUDENT");db.one("SELECT id FROM opportunities WHERE id=? AND status='PUBLISHED'",id);
  if(enabled)db.update("INSERT INTO bookmarks(student_id,opportunity_id) SELECT ?,? WHERE NOT EXISTS(SELECT 1 FROM bookmarks WHERE student_id=? AND opportunity_id=?)",user.get("id"),id,user.get("id"),id);
  else db.update("DELETE FROM bookmarks WHERE student_id=? AND opportunity_id=?",user.get("id"),id);
 }
 @Transactional public Map<String,Object> apply(Map<String,Object>user,String jobId,Requests.Apply input){
  role(user,"STUDENT");
  // A stable lock order serializes applications/profile-sensitive operations and scheduling.
  var current=db.one("SELECT * FROM users WHERE id=? FOR UPDATE",user.get("id"));
  var job=db.one("SELECT * FROM opportunities WHERE id=? FOR UPDATE",jobId);
  require(s(job,"status").equals("PUBLISHED")&&!LocalDate.parse(s(job,"deadline")).isBefore(LocalDate.now(ZoneOffset.UTC)),"This opportunity is closed");
  var reasons=eligibility(current,job);require(reasons.isEmpty(),String.join("; ",reasons));
  String snapshot;try{snapshot=json.writeValueAsString(safeUser(current));}catch(Exception ex){throw new IllegalStateException(ex);}
  String id=id();db.update("INSERT INTO applications(id,student_id,opportunity_id,cover_note,profile_snapshot) VALUES(?,?,?,?,?)",id,user.get("id"),jobId,input.coverNote(),snapshot);
  event(id,"APPLIED","Application submitted");return db.one("SELECT * FROM applications WHERE id=?",id);
 }
 void event(String application,String status,String note){db.update("INSERT INTO application_events(id,application_id,status,note) VALUES(?,?,?,?)",id(),application,status,note);}
 public List<Map<String,Object>> applications(Map<String,Object>user){
  var rows=db.list("SELECT a.*,o.title,o.company,o.kind,u.name AS student_name,u.email AS student_email FROM applications a JOIN opportunities o ON a.opportunity_id=o.id JOIN users u ON a.student_id=u.id WHERE "+scope(user)+" ORDER BY a.created_at DESC,a.id LIMIT 500",user.get("id"));
  rows.forEach(r->r.put("events",db.list("SELECT status,note,created_at FROM application_events WHERE application_id=? ORDER BY created_at,id",r.get("id"))));return rows;
 }
 Map<String,Object> accessibleApplication(Map<String,Object>user,String id){return db.one("SELECT a.*,o.owner_id FROM applications a JOIN opportunities o ON o.id=a.opportunity_id WHERE a.id=? AND "+scope(user),id,user.get("id"));}
 @Transactional public void stage(Map<String,Object>user,String id,Requests.Stage p){
  accessibleApplication(user,id);
  var app=db.one("SELECT * FROM applications WHERE id=? FOR UPDATE",id);String from=s(app,"status");
  boolean student=s(user,"role").equals("STUDENT");
  boolean valid=student ? (p.status().equals("WITHDRAWN")&&Set.of("APPLIED","SHORTLISTED","INTERVIEW","OFFERED").contains(from))||(from.equals("OFFERED")&&p.status().equals("ACCEPTED")) : switch(from){
   case "APPLIED"->Set.of("SHORTLISTED","REJECTED").contains(p.status());
   case "SHORTLISTED"->p.status().equals("REJECTED");
   case "INTERVIEW"->Set.of("OFFERED","REJECTED").contains(p.status());default->false;
  };
  require(valid,"That application status change is not allowed");
  db.update("UPDATE applications SET status=? WHERE id=?",p.status(),id);event(id,p.status(),p.note());
  if(Set.of("WITHDRAWN","REJECTED","OFFERED").contains(p.status()))db.update("UPDATE interviews SET cancelled=TRUE WHERE application_id=? AND starts_at>CURRENT_TIMESTAMP",id);
 }
 public List<Map<String,Object>> interviews(Map<String,Object>user){return db.list("SELECT i.*,o.title,o.company,u.name AS student_name FROM interviews i JOIN applications a ON a.id=i.application_id JOIN opportunities o ON o.id=a.opportunity_id JOIN users u ON u.id=a.student_id WHERE "+scope(user)+" ORDER BY i.starts_at DESC LIMIT 500",user.get("id"));}
 @Transactional public void schedule(Map<String,Object>user,String applicationId,Requests.Schedule input){
  role(user,"RECRUITER","OFFICER");var visible=accessibleApplication(user,applicationId);
  // Lock both calendar participants in deterministic order, then re-read the application.
  var ids=new TreeSet<>(List.of(s(visible,"studentId"),s(user,"id")));for(String id:ids)db.one("SELECT id FROM users WHERE id=? FOR UPDATE",id);
  var app=db.one("SELECT * FROM applications WHERE id=? FOR UPDATE",applicationId);
  require(Set.of("SHORTLISTED","INTERVIEW").contains(s(app,"status")),"Shortlist the application before scheduling");
  long minutes=Duration.between(input.startsAt(),input.endsAt()).toMinutes();require(minutes>=15&&minutes<=240,"Interview duration must be 15–240 minutes");
  require(db.count("SELECT COUNT(*) FROM interviews i JOIN applications a ON a.id=i.application_id WHERE i.cancelled=FALSE AND (a.student_id=? OR i.scheduled_by=?) AND i.starts_at<? AND i.ends_at>?",app.get("studentId"),user.get("id"),input.endsAt(),input.startsAt())==0,"The student or interviewer already has an interview during that time");
  db.update("INSERT INTO interviews(id,application_id,scheduled_by,starts_at,ends_at,location,note) VALUES(?,?,?,?,?,?,?)",id(),applicationId,user.get("id"),input.startsAt(),input.endsAt(),input.location(),input.note());
  db.update("UPDATE applications SET status='INTERVIEW' WHERE id=?",applicationId);event(applicationId,"INTERVIEW","Interview scheduled: "+input.startsAt());
 }
 @Transactional public void cancel(Map<String,Object>user,String interviewId){
  role(user,"RECRUITER","OFFICER");var interview=db.one("SELECT * FROM interviews WHERE id=?",interviewId);accessibleApplication(user,s(interview,"applicationId"));
  db.update("UPDATE interviews SET cancelled=TRUE WHERE id=?",interviewId);event(s(interview,"applicationId"),"INTERVIEW","Interview cancelled");
 }
 public Map<String,Object> dashboard(Map<String,Object>user){
  String scope=scope(user);Object id=user.get("id");
  var stages=db.list("SELECT a.status,COUNT(*) AS total FROM applications a JOIN opportunities o ON a.opportunity_id=o.id WHERE "+scope+" GROUP BY a.status",id);
  long total=stages.stream().mapToLong(r->((Number)r.get("total")).longValue()).sum();
  long offers=stages.stream().filter(r->Set.of("OFFERED","ACCEPTED").contains(s(r,"status"))).mapToLong(r->((Number)r.get("total")).longValue()).sum();
  long interviews=db.count("SELECT COUNT(*) FROM interviews i JOIN applications a ON a.id=i.application_id JOIN opportunities o ON a.opportunity_id=o.id WHERE "+scope+" AND i.cancelled=FALSE AND i.starts_at>CURRENT_TIMESTAMP",id);
  long opportunities=db.count("SELECT COUNT(*) FROM opportunities WHERE status='PUBLISHED' AND deadline>=CURRENT_DATE"+(s(user,"role").equals("RECRUITER")?" AND owner_id=?":" AND ? IS NOT NULL"),id);
  return Map.of("applications",total,"offers",offers,"interviews",interviews,"opportunities",opportunities,"stages",stages,"generatedAt",Instant.now().toString());
 }
}
