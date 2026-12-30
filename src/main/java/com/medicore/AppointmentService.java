package com.medicore;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Service
class AppointmentService {
 final JdbcTemplate db;
 static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
 AppointmentService(JdbcTemplate db){this.db=db;}
 static LocalDateTime now(){return LocalDateTime.now(ZONE);}
 void alert(long patient,String message){db.update("INSERT INTO notifications(recipient,message) SELECT email,? FROM patients WHERE id=?",message,patient);}
 @Transactional public void book(long patient,long doctor,LocalDateTime slot,String reason,String actor){
   if(slot.isBefore(now()) || slot.getHour()<9 || slot.getHour()>=17 || slot.getMinute()%30!=0 || slot.getSecond()!=0 || slot.getNano()!=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a future 30-minute slot between 09:00 and 17:00 IST.");
   if(db.queryForList("SELECT id FROM doctors WHERE id=? FOR UPDATE",doctor).isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Doctor not found.");
   if(db.queryForObject("SELECT COUNT(*) FROM appointments WHERE doctor_id=? AND active_slot=?",Long.class,doctor,slot)>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"That appointment slot is already booked.");
   db.update("INSERT INTO appointments(patient_id,doctor_id,slot,active_slot,reason,status) VALUES(?,?,?,?,?,'BOOKED')",patient,doctor,slot,slot,reason);
   alert(patient,"Appointment confirmed for "+slot.toString().replace('T',' ')+" IST.");
   db.update("INSERT INTO audit_logs(actor,action,detail) VALUES(?,?,?)",actor,"BOOK_APPOINTMENT","Doctor ID "+doctor);
 }
 @Transactional public void change(long id,String status,String actor,String role){
   List<Map<String,Object>> rows=db.queryForList("SELECT a.*,p.email AS patient_email,d.email AS doctor_email FROM appointments a JOIN patients p ON p.id=a.patient_id JOIN doctors d ON d.id=a.doctor_id WHERE a.id=? FOR UPDATE",id);
   if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Appointment not found.");
   Map<String,Object> row=rows.getFirst();
   if(role.equals("PATIENT") && (!actor.equals(row.get("patient_email"))||!status.equals("CANCELLED")) || role.equals("DOCTOR") && !actor.equals(row.get("doctor_email")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not permitted.");
   if(!"BOOKED".equals(row.get("status")) || !Set.of("CANCELLED","COMPLETED").contains(status))throw new ResponseStatusException(HttpStatus.CONFLICT,"Only booked appointments can be cancelled or completed.");
   db.update("UPDATE appointments SET status=?,active_slot=NULL WHERE id=?",status,id);
   alert(((Number)row.get("patient_id")).longValue(),"Appointment #"+id+" "+status.toLowerCase()+".");
   db.update("INSERT INTO audit_logs(actor,action,detail) VALUES(?,?,?)",actor,"APPOINTMENT_"+status,"Appointment #"+id);
 }
 @Transactional public void reschedule(long id,LocalDateTime slot,String actor,String role){
   if(slot.isBefore(now()) || slot.getHour()<9 || slot.getHour()>=17 || slot.getMinute()%30!=0 || slot.getSecond()!=0 || slot.getNano()!=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a future 30-minute slot between 09:00 and 17:00 IST.");
   var rows=db.queryForList("SELECT a.*,p.email AS patient_email FROM appointments a JOIN patients p ON p.id=a.patient_id WHERE a.id=? FOR UPDATE",id);
   if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Appointment not found.");
   var row=rows.getFirst();
   if(role.equals("DOCTOR") || role.equals("PATIENT")&&!actor.equals(row.get("patient_email")))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Not permitted.");
   if(!"BOOKED".equals(row.get("status")))throw new ResponseStatusException(HttpStatus.CONFLICT,"Only booked appointments can be rescheduled.");
   long doctor=((Number)row.get("doctor_id")).longValue();
   db.queryForList("SELECT id FROM doctors WHERE id=? FOR UPDATE",doctor);
   if(db.queryForObject("SELECT COUNT(*) FROM appointments WHERE doctor_id=? AND active_slot=? AND id<>?",Long.class,doctor,slot,id)>0)throw new ResponseStatusException(HttpStatus.CONFLICT,"That appointment slot is already booked.");
   db.update("UPDATE appointments SET slot=?,active_slot=?,reminder_sent=FALSE WHERE id=?",slot,slot,id);
   alert(((Number)row.get("patient_id")).longValue(),"Appointment rescheduled to "+slot.toString().replace('T',' ')+" IST.");
   db.update("INSERT INTO audit_logs(actor,action,detail) VALUES(?,?,?)",actor,"RESCHEDULE_APPOINTMENT","Appointment #"+id);
 }
 @Scheduled(fixedDelay=60000) @Transactional public void reminders(){
   for(Map<String,Object> row:db.queryForList("SELECT id,patient_id,slot FROM appointments WHERE status='BOOKED' AND reminder_sent=FALSE AND slot BETWEEN ? AND ?",now(),now().plusHours(24))){
     if(db.update("UPDATE appointments SET reminder_sent=TRUE WHERE id=? AND reminder_sent=FALSE AND status='BOOKED'",row.get("id"))==1)
       alert(((Number)row.get("patient_id")).longValue(),"Reminder: upcoming appointment at "+row.get("slot")+" IST.");
   }
 }
}
