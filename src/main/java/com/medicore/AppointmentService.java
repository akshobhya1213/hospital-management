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
}
