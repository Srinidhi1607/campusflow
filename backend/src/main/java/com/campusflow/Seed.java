package com.campusflow;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import static com.campusflow.Db.*;

@Component
public class Seed implements CommandLineRunner {
 final Db db;final AuthService auth;final PlacementService placement;final boolean demo;final String email,password;
 Seed(Db db,AuthService auth,PlacementService placement,@Value("${app.demo}")boolean demo,@Value("${app.bootstrap-email}")String email,@Value("${app.bootstrap-password}")String password){this.db=db;this.auth=auth;this.placement=placement;this.demo=demo;this.email=email;this.password=password;}
 @Override @Transactional public void run(String...args){
  if(!email.isBlank()&&db.count("SELECT COUNT(*) FROM users WHERE email=?",email.toLowerCase(Locale.ROOT))==0){
   if(password.length()<12)throw new IllegalArgumentException("BOOTSTRAP_PASSWORD must contain at least 12 characters");
   auth.create("Placement Office",email,password,"OFFICER","");
  }
  if(!demo||db.count("SELECT COUNT(*) FROM users WHERE email='student@campusflow.demo'")>0)return;
  var student=auth.create("Alex Morgan","student@campusflow.demo","CampusFlowDemo!2026","STUDENT","");
  var recruiter=auth.create("Priya Shah","recruiter@campusflow.demo","CampusFlowDemo!2026","RECRUITER","Northstar Labs");
  var officer=auth.create("Jordan Lee","officer@campusflow.demo","CampusFlowDemo!2026","OFFICER","");
  var profile=new Requests.Profile("Alex Morgan","CSE",8.6,2027,0,"React, Java, SQL, Git","Computer science student who enjoys building useful things.","https://example.com/demo-resume");
  placement.profile(student,profile);student=db.one("SELECT * FROM users WHERE id=?",student.get("id"));
  String[] companies={"Northstar Labs","Orbit Systems","Fern Digital","Arcway","Monogram","Vertex Studio"};
  String[] titles={"Software Engineering Intern","Graduate Backend Engineer","Product Design Intern","Data Analyst Intern","Frontend Engineer","Cloud Engineering Intern"};
  String[] skills={"Java, Spring Boot, SQL","Java, PostgreSQL, Redis","Figma, Research, Prototyping","Python, SQL, Analytics","React, TypeScript, CSS","Linux, Docker, Networking"};
  List<Map<String,Object>>jobs=new ArrayList<>();
  for(int i=0;i<companies.length;i++){
   var job=placement.post(i==0?recruiter:officer,new Requests.Opportunity(titles[i],companies[i],i%2==0?"Bengaluru":"Pune",i==1||i==4?"FULL_TIME":"INTERNSHIP",i%3==0?"REMOTE":i%3==1?"HYBRID":"ON_SITE",i==1||i==4?"₹8–12 LPA":"₹25,000–40,000 / month","Work alongside a small, experienced team on products people use every day. You will own a scoped project, receive weekly mentorship, and present your work at the end of the programme.\n\nWe value clear thinking, curiosity, and a willingness to learn. Expect a practical technical conversation and a collaborative project discussion.",skills[i],i==5?9:7,0,"CSE,IT,ECE",2027,LocalDate.now(ZoneOffset.UTC).plusDays(10+i*4)));
   if(i==0)placement.moderate(officer,s(job,"id"),new Requests.Stage("PUBLISHED",""));jobs.add(job);
  }
  var application=placement.apply(student,s(jobs.get(0),"id"),new Requests.Apply("I would love to apply my Java and React experience."));
  placement.stage(recruiter,s(application,"id"),new Requests.Stage("SHORTLISTED","Your project experience is a good fit."));
  var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withHour(9).withMinute(30).withSecond(0).withNano(0);
  placement.schedule(recruiter,s(application,"id"),new Requests.Schedule(start,start.plusMinutes(45),"Video call — link shared by your recruiter","Bring a project you would like to discuss."));
  placement.apply(student,s(jobs.get(1),"id"),new Requests.Apply("Interested in backend engineering."));
  placement.bookmark(student,s(jobs.get(3),"id"),true);
 }
}
