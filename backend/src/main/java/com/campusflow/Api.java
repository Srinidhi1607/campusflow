package com.campusflow;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import static com.campusflow.Db.*;
import static com.campusflow.PlacementService.*;

@RestController @RequestMapping("/api")
public class Api {
 final Db db;final AuthService auth;final PlacementService placement;final DashboardCache cache;final boolean demo;
 Api(Db db,AuthService auth,PlacementService placement,DashboardCache cache,@Value("${app.demo}")boolean demo){this.db=db;this.auth=auth;this.placement=placement;this.cache=cache;this.demo=demo;}
 @SuppressWarnings("unchecked") Map<String,Object> user(Authentication authentication){return (Map<String,Object>)authentication.getPrincipal();}
 @GetMapping("/config") Object config(){return Map.of("demo",demo);}
 @PostMapping("/auth/login") Object login(@Valid @RequestBody Requests.Login p,HttpServletRequest req){auth.limit("ip:"+req.getRemoteAddr());auth.limit("email:"+p.email().toLowerCase(Locale.ROOT));return auth.login(p);}
 @PostMapping("/auth/register") Object register(@Valid @RequestBody Requests.Register p,HttpServletRequest req){auth.limit("ip:"+req.getRemoteAddr());return auth.register(p);}
 @GetMapping("/me") Object me(Authentication a){return safeUser(user(a));}
 @PostMapping("/auth/logout") Object logout(Authentication a){db.update("UPDATE users SET token_version=token_version+1 WHERE id=?",user(a).get("id"));return Map.of("ok",true);}
 @PutMapping("/me/password") Object password(Authentication a,@Valid @RequestBody Requests.Password p){auth.password(user(a),p);return Map.of("ok",true);}
 @PutMapping("/me") Object profile(Authentication a,@Valid @RequestBody Requests.Profile p){return placement.profile(user(a),p);}
 @GetMapping("/opportunities") Object jobs(Authentication a,@RequestParam(defaultValue="")String search,@RequestParam(defaultValue="")String kind,@RequestParam(defaultValue="")String mode,@RequestParam(defaultValue="false")boolean saved,@RequestParam(defaultValue="0")int page){require(page>=0&&page<10000&&search.length()<=200,"Invalid search or page");return placement.opportunities(user(a),search,kind,mode,saved,page);}
 @PostMapping("/opportunities") Object post(Authentication a,@Valid @RequestBody Requests.Opportunity p){return placement.post(user(a),p);}
 @PutMapping("/opportunities/{id}/status") Object moderate(Authentication a,@PathVariable String id,@Valid @RequestBody Requests.Stage p){placement.moderate(user(a),id,p);return Map.of("ok",true);}
 @PutMapping("/opportunities/{id}/bookmark") Object save(Authentication a,@PathVariable String id){placement.bookmark(user(a),id,true);return Map.of("ok",true);}
 @DeleteMapping("/opportunities/{id}/bookmark") Object unsave(Authentication a,@PathVariable String id){placement.bookmark(user(a),id,false);return Map.of("ok",true);}
 @PostMapping("/opportunities/{id}/apply") Object apply(Authentication a,@PathVariable String id,@Valid @RequestBody Requests.Apply p){return placement.apply(user(a),id,p);}
 @GetMapping("/applications") Object applications(Authentication a){return placement.applications(user(a));}
 @PutMapping("/applications/{id}/status") Object stage(Authentication a,@PathVariable String id,@Valid @RequestBody Requests.Stage p){placement.stage(user(a),id,p);return Map.of("ok",true);}
 @PostMapping("/applications/{id}/interviews") Object schedule(Authentication a,@PathVariable String id,@Valid @RequestBody Requests.Schedule p){placement.schedule(user(a),id,p);return Map.of("ok",true);}
 @GetMapping("/interviews") Object interviews(Authentication a){return placement.interviews(user(a));}
 @DeleteMapping("/interviews/{id}") Object cancel(Authentication a,@PathVariable String id){placement.cancel(user(a),id);return Map.of("ok",true);}
 @GetMapping("/dashboard") Object dashboard(Authentication a){return cache.get(user(a));}
 @GetMapping("/recruiters") Object recruiters(Authentication a){role(user(a),"OFFICER");return db.list("SELECT id,name,email,company,created_at FROM users WHERE role='RECRUITER' ORDER BY created_at DESC");}
 @PostMapping("/recruiters") Object recruiter(Authentication a,@Valid @RequestBody Requests.Recruiter p){role(user(a),"OFFICER");return safeUser(auth.create(p.name(),p.email(),p.password(),"RECRUITER",p.company()));}
}
