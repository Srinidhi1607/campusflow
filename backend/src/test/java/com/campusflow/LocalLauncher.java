package com.campusflow;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.SpringApplication;
import java.nio.file.*;
import java.security.SecureRandom;
import java.util.*;

/** Isolated local development only. Production always uses an externally managed PostgreSQL. */
public class LocalLauncher {
 public static void main(String[] args)throws Exception{
  Path root=Path.of("../.local").toAbsolutePath().normalize();Files.createDirectories(root);
  var pg=EmbeddedPostgres.builder().setPort(54329).setDataDirectory(root.resolve("postgres-data").toFile()).setCleanDataDirectory(false).start();
  Runtime.getRuntime().addShutdownHook(new Thread(()->{try{pg.close();}catch(Exception ignored){}}));
  Path key=root.resolve("jwt-secret");if(!Files.exists(key)){byte[] bytes=new byte[48];new SecureRandom().nextBytes(bytes);Files.writeString(key,Base64.getEncoder().encodeToString(bytes));}
  System.setProperty("spring.datasource.url",pg.getJdbcUrl("postgres","postgres"));
  System.setProperty("spring.datasource.username","postgres");System.setProperty("spring.datasource.password","");
  System.setProperty("app.jwt-secret",Files.readString(key));System.setProperty("app.demo","true");
  System.setProperty("server.address","127.0.0.1");
  System.setProperty("server.port","8087");
  System.setProperty("spring.data.redis.url","redis://127.0.0.1:63799");
  Path stop=root.resolve("stop-backend");Files.deleteIfExists(stop);
  var context=SpringApplication.run(CampusFlow.class,args);
  Thread control=new Thread(()->{
   try { while(context.isActive()) { if(Files.exists(stop)){Files.deleteIfExists(stop);context.close();pg.close();return;}Thread.sleep(500); } }
   catch(Exception e){System.err.println("Local shutdown: "+e.getMessage());}
  },"local-shutdown-control");control.setDaemon(true);control.start();
 }
}
