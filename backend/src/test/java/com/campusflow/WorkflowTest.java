package com.campusflow;

import com.fasterxml.jackson.databind.*;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties={"app.jwt-secret=test-secret-with-at-least-thirty-two-bytes-12345","app.demo=false","app.cache-enabled=false","spring.data.redis.url=redis://127.0.0.1:63799"})
@AutoConfigureMockMvc
class WorkflowTest {
 static final EmbeddedPostgres postgres;
 static {try{postgres=EmbeddedPostgres.builder().start();}catch(Exception e){throw new ExceptionInInitializerError(e);}}
 @DynamicPropertySource static void properties(DynamicPropertyRegistry r){r.add("spring.datasource.url",()->postgres.getJdbcUrl("postgres","postgres"));r.add("spring.datasource.username",()->"postgres");r.add("spring.datasource.password",()->"");}
 @AfterAll static void close()throws Exception{postgres.close();}
 @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired Db db;@Autowired PasswordEncoder passwords;@Autowired AuthService auth;@Autowired PlacementService placement;@Autowired JwtEncoder encoder;@Autowired StringRedisTemplate redis;
 static String hash;
 String student,recruiter,officer,otherRecruiter,job;
 final String password="IntegrationTest!2026";
 @BeforeEach void init(){
  for(String table:List.of("interviews","application_events","bookmarks","applications","opportunities","users"))db.update("DELETE FROM "+table);
  if(hash==null)hash=passwords.encode(password);
  for(String[] u:new String[][]{{"s","STUDENT","Student",""},{"r","RECRUITER","Recruiter","Acme"},{"o","OFFICER","Officer",""},{"r2","RECRUITER","Other recruiter","Other"}})
   db.update("INSERT INTO users(id,email,password_hash,name,role,company,department,cgpa,graduation_year,skills,resume_url) VALUES(?,?,?,?,?,?,'CSE',8.5,2027,'Java, React','https://example.com/resume')",u[0],u[0]+"@test.dev",hash,u[2],u[1],u[3]);
  student=token("s");recruiter=token("r");officer=token("o");otherRecruiter=token("r2");
  job=Db.s(placement.post(user("r"),opportunity()),"id");placement.moderate(user("o"),job,new Requests.Stage("PUBLISHED",""));
 }
 Map<String,Object> user(String id){return db.one("SELECT * FROM users WHERE id=?",id);}
 String token(String id){return Security.token(encoder,user(id));}
 Requests.Opportunity opportunity(){return new Requests.Opportunity("Java Intern","Acme","Bengaluru","INTERNSHIP","HYBRID","₹30,000/month","Build Java services with a mentor.","Java, SQL",7,0,"CSE,IT",2027,LocalDate.now(ZoneOffset.UTC).plusDays(10));}
 MvcResult call(String method,String path,String token,Object body)throws Exception{
  var req=switch(method){case "POST"->post(path);case "PUT"->put(path);case "DELETE"->delete(path);default->get(path);};
  if(token!=null)req.header("Authorization","Bearer "+token);if(body!=null)req.contentType("application/json").content(json.writeValueAsString(body));return mvc.perform(req).andReturn();
 }
 JsonNode body(MvcResult result)throws Exception{return json.readTree(result.getResponse().getContentAsString());}
 void status(int expected,MvcResult result)throws Exception{assertEquals(expected,result.getResponse().getStatus(),result.getResponse().getContentAsString());}
 String apply()throws Exception{var r=call("POST","/api/opportunities/"+job+"/apply",student,Map.of("coverNote","A real application"));status(200,r);return body(r).get("id").asText();}
 @Test void authAndRoleEscalation()throws Exception{
  status(401,call("GET","/api/me",null,null));
  status(401,call("POST","/api/auth/login",null,Map.of("email","s@test.dev","password","wrong")));
  var login=call("POST","/api/auth/login",null,Map.of("email","s@test.dev","password",password));status(200,login);assertFalse(body(login).get("user").has("passwordHash"));
  status(400,call("POST","/api/auth/register",null,Map.of("name","Bad","email","bad@test.dev","password",password,"role","OFFICER")));
  status(403,call("POST","/api/recruiters",student,Map.of("name","Bad","email","bad@test.dev","password",password,"company","Acme")));
 }
 @Test void registrationCreatesStudentOnly()throws Exception{
  var r=call("POST","/api/auth/register",null,Map.of("name","New Student","email","NEW@test.dev","password",password));status(200,r);assertEquals("STUDENT",body(r).get("user").get("role").asText());assertEquals("new@test.dev",body(r).get("user").get("email").asText());
  status(409,call("POST","/api/auth/register",null,Map.of("name","Again","email","new@test.dev","password",password)));
 }
 @Test void developmentOriginsWorkAndOtherOriginsAreDenied()throws Exception{
  for(String origin:List.of("http://localhost:5173","http://127.0.0.1:5173"))status(200,mvc.perform(get("/api/me").header("Origin",origin).header("Authorization","Bearer "+student)).andReturn());
  status(403,mvc.perform(get("/api/me").header("Origin","https://untrusted.example").header("Authorization","Bearer "+student)).andReturn());
 }
 @Test void tamperedExpiredAndRevokedTokensFail()throws Exception{
  status(401,call("GET","/api/me",student.substring(0,student.length()-8)+"AAAAAAAA",null));
  var expired=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),JwtClaimsSet.builder().issuer("campusflow").subject("s").issuedAt(Instant.now().minusSeconds(500)).expiresAt(Instant.now().minusSeconds(400)).claim("ver",0).build())).getTokenValue();
  status(401,call("GET","/api/me",expired,null));status(200,call("POST","/api/auth/logout",student,null));status(401,call("GET","/api/me",student,null));
 }
 @Test void passwordChangeRevokesAllSessions()throws Exception{
  status(200,call("PUT","/api/me/password",student,Map.of("currentPassword",password,"newPassword","AChangedPassword!2027")));
  status(401,call("GET","/api/me",student,null));status(200,call("POST","/api/auth/login",null,Map.of("email","s@test.dev","password","AChangedPassword!2027")));
 }
 @Test void pendingJobsAndOwnershipAreProtected()throws Exception{
  var pending=placement.post(user("r2"),opportunity());
  var r=call("GET","/api/opportunities",student,null);status(200,r);assertEquals(1,body(r).get("total").asInt());
  status(403,call("PUT","/api/opportunities/"+job+"/status",otherRecruiter,Map.of("status","CLOSED","note","")));
  status(400,call("PUT","/api/opportunities/"+pending.get("id")+"/status",otherRecruiter,Map.of("status","PUBLISHED","note","")));
  status(200,call("PUT","/api/opportunities/"+pending.get("id")+"/status",officer,Map.of("status","PUBLISHED","note","")));
 }
 @Test void eligibilityDuplicateAndSnapshot()throws Exception{
  db.update("UPDATE users SET cgpa=6 WHERE id='s'");status(400,call("POST","/api/opportunities/"+job+"/apply",student,Map.of("coverNote","")));
  db.update("UPDATE users SET cgpa=8.5 WHERE id='s'");String id=apply();status(409,call("POST","/api/opportunities/"+job+"/apply",student,Map.of("coverNote","")));
  db.update("UPDATE users SET cgpa=9.5 WHERE id='s'");assertEquals(8.5,json.readTree(Db.s(db.one("SELECT * FROM applications WHERE id=?",id),"profileSnapshot")).get("cgpa").asDouble());
  assertEquals(1,db.count("SELECT COUNT(*) FROM application_events WHERE application_id=?",id));
 }
 @Test void allAcademicRulesAndClosedDeadlineAreEnforced()throws Exception{
  for(String mutation:List.of("department='MECH'","graduation_year=2026","backlogs=1","resume_url=''")){
   db.update("UPDATE users SET department='CSE',graduation_year=2027,backlogs=0,resume_url='https://example.com/resume' WHERE id='s'");
   db.update("UPDATE users SET "+mutation+" WHERE id='s'");
   status(400,call("POST","/api/opportunities/"+job+"/apply",student,Map.of("coverNote","")));
  }
  db.update("UPDATE opportunities SET deadline=? WHERE id=?",LocalDate.now().minusDays(1),job);status(400,call("POST","/api/opportunities/"+job+"/apply",student,Map.of("coverNote","")));
 }
 @Test void concurrentApplicationsCreateExactlyOneRecord()throws Exception{
  var pool=Executors.newFixedThreadPool(2);try{
   Callable<Boolean> attempt=()->{try{placement.apply(user("s"),job,new Requests.Apply(""));return true;}catch(org.springframework.dao.DataIntegrityViolationException e){return false;}};
   var results=pool.invokeAll(List.of(attempt,attempt));assertEquals(1,results.stream().filter(f->{try{return f.get();}catch(Exception e){throw new RuntimeException(e);}}).count());assertEquals(1,db.count("SELECT COUNT(*) FROM applications"));
  }finally{pool.shutdownNow();}
 }
 @Test void statusAndObjectAccessAreEnforced()throws Exception{
  String id=apply();status(400,call("PUT","/api/applications/"+id+"/status",student,Map.of("status","OFFERED","note","")));
  status(404,call("PUT","/api/applications/"+id+"/status",otherRecruiter,Map.of("status","SHORTLISTED","note","")));
  assertEquals(0,body(call("GET","/api/applications",otherRecruiter,null)).size());
  status(200,call("PUT","/api/applications/"+id+"/status",recruiter,Map.of("status","SHORTLISTED","note","Good fit")));
  status(200,call("PUT","/api/applications/"+id+"/status",student,Map.of("status","WITHDRAWN","note","")));
  status(400,call("PUT","/api/applications/"+id+"/status",recruiter,Map.of("status","OFFERED","note","")));
 }
 @Test void schedulingConflictsDurationAndCancellation()throws Exception{
  String id=apply();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);var schedule=new Requests.Schedule(start,start.plusMinutes(45),"Room 204","Bring a project");
  status(400,call("POST","/api/applications/"+id+"/interviews",recruiter,schedule));
  placement.stage(user("r"),id,new Requests.Stage("SHORTLISTED",""));status(200,call("POST","/api/applications/"+id+"/interviews",recruiter,schedule));
  status(400,call("POST","/api/applications/"+id+"/interviews",recruiter,schedule));
  status(400,call("POST","/api/applications/"+id+"/interviews",recruiter,new Requests.Schedule(start.plusDays(1),start.plusDays(1).plusMinutes(5),"Room 204","")));
  String interview=Db.s(db.one("SELECT * FROM interviews WHERE application_id=?",id),"id");
  status(403,call("DELETE","/api/interviews/"+interview,student,null));status(404,call("DELETE","/api/interviews/"+interview,otherRecruiter,null));
  status(200,call("DELETE","/api/interviews/"+interview,recruiter,null));status(200,call("POST","/api/applications/"+id+"/interviews",recruiter,schedule));
 }
 @Test void endToEndOfferAcceptance()throws Exception{
  String id=apply();placement.stage(user("r"),id,new Requests.Stage("SHORTLISTED",""));var start=OffsetDateTime.now().plusDays(1);placement.schedule(user("r"),id,new Requests.Schedule(start,start.plusHours(1),"Video call",""));
  status(200,call("PUT","/api/applications/"+id+"/status",recruiter,Map.of("status","OFFERED","note","Congratulations")));
  status(200,call("PUT","/api/applications/"+id+"/status",student,Map.of("status","ACCEPTED","note","")));
  assertEquals(5,db.count("SELECT COUNT(*) FROM application_events WHERE application_id=?",id));assertEquals(1,body(call("GET","/api/dashboard",student,null)).get("offers").asInt());
 }
 @Test void filtersBookmarksAndInputValidation()throws Exception{
  status(200,call("PUT","/api/opportunities/"+job+"/bookmark",student,null));assertEquals(1,body(call("GET","/api/opportunities?saved=true&search=Java&kind=INTERNSHIP&mode=HYBRID",student,null)).get("total").asInt());
  assertEquals(0,body(call("GET","/api/opportunities?search=%25",student,null)).get("total").asInt());
  status(400,call("GET","/api/opportunities?page=-1",student,null));
  status(400,call("PUT","/api/me",student,new Requests.Profile("Student","CSE",8,2027,0,"Java","","javascript:alert(1)")));
  status(400,call("PUT","/api/me",student,new Requests.Profile("Student","CSE",11,2027,0,"Java","","https://example.com")));
 }
 @Test @EnabledIfSystemProperty(named="campusflow.redis.test",matches="true") void realRedisCachesAndIsolatesDashboards()throws Exception{
  var cache=new DashboardCache(redis,json,placement,true);redis.delete(List.of("campusflow:dashboard:v1:STUDENT:s","campusflow:dashboard:v1:RECRUITER:r"));
  assertEquals(0,((Number)cache.get(user("s")).get("applications")).intValue());apply();
  assertEquals(0,((Number)cache.get(user("s")).get("applications")).intValue());
  assertEquals(1,((Number)cache.get(user("r")).get("applications")).intValue());
  Long ttl=redis.getExpire("campusflow:dashboard:v1:STUDENT:s");assertTrue(ttl>0&&ttl<=30);
  redis.delete("campusflow:dashboard:v1:STUDENT:s");assertEquals(1,((Number)cache.get(user("s")).get("applications")).intValue());
 }
}
