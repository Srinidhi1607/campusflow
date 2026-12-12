package com.campusflow;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.*;
@Service
public class DashboardCache {
 final StringRedisTemplate redis;final ObjectMapper json;final PlacementService placement;final boolean enabled;
 DashboardCache(StringRedisTemplate redis,ObjectMapper json,PlacementService placement,@Value("${app.cache-enabled}")boolean enabled){this.redis=redis;this.json=json;this.placement=placement;this.enabled=enabled;}
 public Map<String,Object> get(Map<String,Object>user){
  String key="campusflow:dashboard:v1:"+Db.s(user,"role")+":"+Db.s(user,"id");
  if(enabled)try{String value=redis.opsForValue().get(key);if(value!=null)return json.readValue(value,new TypeReference<>(){});}catch(Exception ignored){}
  var stats=placement.dashboard(user);
  if(enabled)try{redis.opsForValue().set(key,json.writeValueAsString(stats),Duration.ofSeconds(30));}catch(Exception ignored){}
  return stats;
 }
}
