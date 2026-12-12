package com.campusflow;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@Component
public class Db {
 final JdbcTemplate jdbc;
 public Db(JdbcTemplate jdbc) { this.jdbc=jdbc; }
 public List<Map<String,Object>> list(String sql, Object... args) {
  return jdbc.query(sql, (rs,n) -> {
   Map<String,Object> row=new LinkedHashMap<>();
   for(int i=1;i<=rs.getMetaData().getColumnCount();i++) {
    String raw=rs.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT);
    StringBuilder key=new StringBuilder(); boolean upper=false;
    for(char c:raw.toCharArray()) { if(c=='_') upper=true; else {key.append(upper?Character.toUpperCase(c):c); upper=false;} }
    Object v=rs.getObject(i);
    if(v instanceof java.sql.Date date) v=date.toLocalDate().toString();
    if(v instanceof java.sql.Timestamp stamp) v=stamp.toInstant().toString();
    row.put(key.toString(),v);
   }
   return row;
  },args);
 }
 public Map<String,Object> one(String sql,Object...args) {
  var rows=list(sql,args); if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Record not found"); return rows.get(0);
 }
 public int update(String sql,Object...args) { return jdbc.update(sql,args); }
 public long count(String sql,Object...args) { return jdbc.queryForObject(sql,Long.class,args); }
 public static String id() {return UUID.randomUUID().toString();}
 public static String s(Map<String,Object> row,String key) {return Objects.toString(row.get(key),"");}
 public static double n(Map<String,Object> row,String key) {return ((Number)row.get(key)).doubleValue();}
 public static Map<String,Object> safeUser(Map<String,Object> user) { var copy=new LinkedHashMap<>(user);copy.remove("passwordHash");copy.remove("tokenVersion");return copy; }
}
