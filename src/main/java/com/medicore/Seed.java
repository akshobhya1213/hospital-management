package com.medicore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
@Component
class Seed implements CommandLineRunner {
 private final JdbcTemplate db; private final PasswordEncoder encoder;
 @Value("${app.demo-mode}") boolean demo;
 @Value("${app.demo-password}") String demoPassword;
 @Value("${app.admin-password}") String adminPassword;
 Seed(JdbcTemplate db,PasswordEncoder encoder){this.db=db;this.encoder=encoder;}
 void user(String email,String name,String role,String pass){ db.update("INSERT INTO users(email,name,role,password_hash) VALUES(?,?,?,?)",email,name,role,encoder.encode(pass)); }
 @Transactional public void run(String... args){
   if(db.queryForObject("SELECT COUNT(*) FROM users",Long.class)>0)return;
   if(!demo && adminPassword.length()<12)throw new IllegalStateException("Set ADMIN_PASSWORD (12+ characters) when DEMO_MODE=false");
   user("admin@medicore.demo","Hospital Admin","ADMIN",demo?demoPassword:adminPassword);
   if(!demo)return;
   user("doctor@medicore.demo","Dr. Ananya Rao","DOCTOR",demoPassword);
   user("reception@medicore.demo","Front Desk","RECEPTIONIST",demoPassword);
   user("patient@medicore.demo","Aarav Kumar","PATIENT",demoPassword);
 }
}
