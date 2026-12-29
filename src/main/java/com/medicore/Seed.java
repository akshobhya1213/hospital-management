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
   db.update("INSERT INTO patients(name,email,phone,age,blood_group) VALUES(?,?,?,?,?)","Aarav Kumar","patient@medicore.demo","555-0101",28,"O+");
   db.update("INSERT INTO patients(name,email,phone,age,blood_group) VALUES(?,?,?,?,?)","Meera Shah","meera@example.test","555-0102",35,"A+");
   db.update("INSERT INTO patients(name,email,phone,age,blood_group) VALUES(?,?,?,?,?)","Vikram Sen","vikram@example.test","555-0103",44,"B+");
   db.update("INSERT INTO doctors(name,email,specialty,hours) VALUES(?,?,?,?)","Dr. Ananya Rao","doctor@medicore.demo","General Medicine","09:00–17:00");
   db.update("INSERT INTO doctors(name,email,specialty,hours) VALUES(?,?,?,?)","Dr. Kiran Mehta","kiran@example.test","Cardiology","09:00–17:00");
   db.update("INSERT INTO doctors(name,email,specialty,hours) VALUES(?,?,?,?)","Dr. Nisha Patel","nisha@example.test","Dermatology","09:00–17:00");
   Long p=db.queryForObject("SELECT id FROM patients WHERE email='patient@medicore.demo'",Long.class);
   Long d=db.queryForObject("SELECT id FROM doctors WHERE email='doctor@medicore.demo'",Long.class);
   LocalDateTime slot=LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")).plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);
   db.update("INSERT INTO appointments(patient_id,doctor_id,slot,active_slot,status,reason) VALUES(?,?,?,?,?,?)",p,d,slot,slot,"BOOKED","Routine check-up");
   db.update("INSERT INTO bills(patient_id,description,amount,status) VALUES(?,?,?,?)",p,"Consultation",650,"UNPAID");
   for(String[] med:new String[][]{{"Sterile dressings","42","10"},{"Saline solution","8","15"},{"Disposable gloves","120","25"}}) db.update("INSERT INTO medicines(name,quantity,reorder_level) VALUES(?,?,?)",med[0],Integer.parseInt(med[1]),Integer.parseInt(med[2]));
   for(int i=1;i<=6;i++)db.update("INSERT INTO beds(code,ward) VALUES(?,?)","B-"+String.format("%02d",i),i<=4?"General":"Observation");
   db.update("INSERT INTO notifications(recipient,message) VALUES(?,?)","patient@medicore.demo","Welcome to the MediCore appointment portal.");
 }
}
