package com.campusflow;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

@Configuration
public class Security {
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}
 @Bean JwtEncoder jwtEncoder(@Value("${app.jwt-secret}") String secret){ checkSecret(secret);return new NimbusJwtEncoder(new ImmutableSecret<>(secret.getBytes(StandardCharsets.UTF_8))); }
 @Bean JwtDecoder jwtDecoder(@Value("${app.jwt-secret}") String secret){
  checkSecret(secret);
  var decoder=NimbusJwtDecoder.withSecretKey(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256")).macAlgorithm(MacAlgorithm.HS256).build();
  decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("campusflow"));return decoder;
 }
 private void checkSecret(String secret){if(secret.getBytes(StandardCharsets.UTF_8).length<32)throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");}
 @Bean SecurityFilterChain chain(HttpSecurity http,JwtDecoder decoder,Db db,@Value("${app.allowed-origins}")String origins)throws Exception{
  var cors=new CorsConfiguration();cors.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).toList());
  cors.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));cors.setAllowedHeaders(List.of("Authorization","Content-Type"));
  var source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/api/**",cors);
  return http.cors(c->c.configurationSource(source))
   // All API authentication uses an explicit Bearer header, never ambient cookies.
   .csrf(c->c.disable()).sessionManagement(c->c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .authorizeHttpRequests(a->a.requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
    .requestMatchers("/api/auth/login","/api/auth/register","/api/config","/actuator/health").permitAll()
    .requestMatchers("/api/**").authenticated().anyRequest().permitAll())
   .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->{res.setStatus(401);res.setContentType("application/json");res.getWriter().write("{\"message\":\"Please sign in to continue\"}");}))
   .headers(h->h.contentSecurityPolicy(c->c.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'self'")))
   .addFilterBefore(new OncePerRequestFilter(){
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws ServletException,IOException{
     String header=req.getHeader("Authorization");
     if(header!=null&&header.startsWith("Bearer ")){
      try{
       Jwt jwt=decoder.decode(header.substring(7));var user=db.one("SELECT * FROM users WHERE id=?",jwt.getSubject());
       if(((Number)jwt.getClaim("ver")).intValue()!=((Number)user.get("tokenVersion")).intValue())throw new IllegalArgumentException();
       SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null,List.of(new SimpleGrantedAuthority("ROLE_"+Db.s(user,"role")))));
      }catch(Exception ex){res.setStatus(401);res.setContentType("application/json");res.getWriter().write("{\"message\":\"Your session expired. Please sign in again.\"}");return;}
     }
     chain.doFilter(req,res);
    }
   },UsernamePasswordAuthenticationFilter.class).build();
 }
 public static String token(JwtEncoder encoder,Map<String,Object> user){
  var now=Instant.now();return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),JwtClaimsSet.builder().issuer("campusflow").subject(Db.s(user,"id")).issuedAt(now).expiresAt(now.plusSeconds(3600)).claim("ver",user.get("tokenVersion")).build())).getTokenValue();
 }
}
