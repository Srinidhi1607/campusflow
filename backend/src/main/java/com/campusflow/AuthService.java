package com.campusflow;

import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
 final Db db;final PasswordEncoder passwords;final JwtEncoder encoder;
 private final Map<String,Window> attempts=new ConcurrentHashMap<>();
 private final String dummy;
 private record Window(long start,int count){}
 AuthService(Db db,PasswordEncoder passwords,JwtEncoder encoder){this.db=db;this.passwords=passwords;this.encoder=encoder;dummy=passwords.encode(UUID.randomUUID().toString());}
 public synchronized void limit(String key){
  long now=System.currentTimeMillis();attempts.entrySet().removeIf(e->now-e.getValue().start>900000);
  Window w=attempts.getOrDefault(key,new Window(now,0));
  if(w.count>=(key.startsWith("ip:")?120:20)||attempts.size()>10000)throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts. Try again in 15 minutes.");
  attempts.put(key,new Window(w.start,w.count+1));
 }
 public Map<String,Object> login(Requests.Login input){
  var users=db.list("SELECT * FROM users WHERE email=?",input.email().trim().toLowerCase(Locale.ROOT));
  String hash=users.isEmpty()?dummy:Db.s(users.get(0),"passwordHash");
  if(!passwords.matches(input.password(),hash)||users.isEmpty())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email or password is incorrect");
  return session(users.get(0));
 }
 @Transactional public Map<String,Object> register(Requests.Register input){return session(create(input.name(),input.email(),input.password(),"STUDENT",""));}
 public Map<String,Object> create(String name,String email,String password,String role,String company){
  if(password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password must be at most 72 UTF-8 bytes");
  String id=Db.id();db.update("INSERT INTO users(id,name,email,password_hash,role,company) VALUES(?,?,?,?,?,?)",id,name.trim(),email.trim().toLowerCase(Locale.ROOT),passwords.encode(password),role,company);
  return db.one("SELECT * FROM users WHERE id=?",id);
 }
 Map<String,Object> session(Map<String,Object> user){return Map.of("token",Security.token(encoder,user),"user",Db.safeUser(user));}
 @Transactional public void password(Map<String,Object>user,Requests.Password input){
  if(!passwords.matches(input.currentPassword(),Db.s(user,"passwordHash")))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Current password is incorrect");
  if(input.newPassword().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password must be at most 72 UTF-8 bytes");
  db.update("UPDATE users SET password_hash=?,token_version=token_version+1 WHERE id=?",passwords.encode(input.newPassword()),user.get("id"));
 }
}
