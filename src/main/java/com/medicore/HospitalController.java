package com.medicore;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController @RequestMapping("/api")
class HospitalController {
 final JdbcTemplate db; final PasswordEncoder password; final JwtEncoder jwt; final DoctorDirectory directory; final AppointmentService appointments; final ChatClient ai;
 @Value("${spring.ai.openai.api-key}") String aiKey;
 HospitalController(JdbcTemplate db,PasswordEncoder password,JwtEncoder jwt,DoctorDirectory directory,AppointmentService appointments,ChatClient.Builder builder){this.db=db;this.password=password;this.jwt=jwt;this.directory=directory;this.appointments=appointments;this.ai=builder.build();}
 static String role(Jwt j){return j.getClaimAsStringList("roles").getFirst();}
 static void require(Jwt j,String... roles){if(!Arrays.asList(roles).contains(role(j)))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Your role cannot perform this action.");}
 static String str(Map<String,Object> m,String k,int limit){String v=Objects.toString(m.get(k),"").trim();if(v.isEmpty()||v.length()>limit)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,k+" is required (max "+limit+" characters).");return v;}
 static String optional(Map<String,Object> m,String k,int limit){String v=Objects.toString(m.get(k),"").trim();if(v.length()>limit)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,k+" too long.");return v;}
 static long id(Map<String,Object> m,String k){return Long.parseLong(str(m,k,20));}
 static String email(Map<String,Object> m){String e=str(m,"email",160).toLowerCase(Locale.ROOT);if(!e.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid email.");return e;}
 static Map<String,String> ok(){return Map.of("message","Saved successfully");}
 void audit(Jwt j,String action,String detail){db.update("INSERT INTO audit_logs(actor,action,detail) VALUES(?,?,?)",j.getSubject(),action,detail);}
 long ownPatient(Jwt j){return db.queryForObject("SELECT id FROM patients WHERE email=?",Long.class,j.getSubject());}
 long ownDoctor(Jwt j){return db.queryForObject("SELECT id FROM doctors WHERE email=?",Long.class,j.getSubject());}
 boolean staff(Jwt j){return Set.of("ADMIN","RECEPTIONIST").contains(role(j));}
 @GetMapping("/health") Map<String,String> health(){db.queryForObject("SELECT 1",Integer.class);return Map.of("status","UP");}
 @PostMapping("/auth/login") Map<String,Object> login(@RequestBody Map<String,Object> body){
   var rows=db.queryForList("SELECT * FROM users WHERE email=?",str(body,"email",160).toLowerCase(Locale.ROOT));
   if(rows.isEmpty()||!password.matches(str(body,"password",100),String.valueOf(rows.getFirst().get("password_hash"))))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Incorrect email or password.");
   var user=rows.getFirst();String role=(String)user.get("role"),name=(String)user.get("name"),email=(String)user.get("email");
   return Map.of("token",SecurityConfig.token(jwt,email,role,name),"role",role,"name",name,"email",email);
 }
 @GetMapping("/dashboard") Map<String,Object> dashboard(@AuthenticationPrincipal Jwt j){
   var ap=appointments(j); Map<String,Object> result=new LinkedHashMap<>();result.put("appointments",ap.size());result.put("booked",ap.stream().filter(a->"BOOKED".equals(a.get("status"))).count());result.put("doctors",directory.list().size());
   if(staff(j)){result.put("patients",db.queryForObject("SELECT COUNT(*) FROM patients",Long.class));result.put("availableBeds",db.queryForObject("SELECT COUNT(*) FROM beds WHERE patient_id IS NULL",Long.class));result.put("lowStock",db.queryForObject("SELECT COUNT(*) FROM medicines WHERE quantity<=reorder_level",Long.class));result.put("revenue",db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM bills WHERE status='PAID'",BigDecimal.class));}
   result.put("recent",ap.stream().limit(6).toList());return result;
 }
 @GetMapping("/patients") List<Map<String,Object>> patients(@AuthenticationPrincipal Jwt j){
   if(staff(j))return db.queryForList("SELECT * FROM patients ORDER BY id DESC");
   if(role(j).equals("PATIENT"))return db.queryForList("SELECT * FROM patients WHERE email=?",j.getSubject());
   return db.queryForList("SELECT DISTINCT p.* FROM patients p JOIN appointments a ON a.patient_id=p.id WHERE a.doctor_id=? AND a.status<>'CANCELLED' ORDER BY p.id DESC",ownDoctor(j));
 }
 @PostMapping("/patients") @Transactional Map<String,String> addPatient(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){
   require(j,"ADMIN","RECEPTIONIST");String name=str(b,"name",120),email=email(b);int age=Integer.parseInt(str(b,"age",3));if(age<0||age>130)throw new IllegalArgumentException();
   db.update("INSERT INTO patients(name,email,phone,age,blood_group) VALUES(?,?,?,?,?)",name,email,optional(b,"phone",30),age,optional(b,"blood_group",10));
   String pass=optional(b,"password",72);if(!pass.isBlank()){if(pass.length()<12)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password needs at least 12 characters.");db.update("INSERT INTO users(email,name,role,password_hash) VALUES(?,?,'PATIENT',?)",email,name,password.encode(pass));}
   audit(j,"CREATE_PATIENT",email);return ok();
 }
 @GetMapping("/doctors") List<Map<String,Object>> doctors(){return directory.list();}
 @PostMapping("/doctors") @Transactional @CacheEvict(value="doctors",allEntries=true) Map<String,String> addDoctor(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){
   require(j,"ADMIN");String name=str(b,"name",120),email=email(b),pass=str(b,"password",72);if(pass.length()<12)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password needs at least 12 characters.");
   db.update("INSERT INTO doctors(name,email,specialty,hours) VALUES(?,?,?,'09:00–17:00')",name,email,str(b,"specialty",100));db.update("INSERT INTO users(email,name,role,password_hash) VALUES(?,?,'DOCTOR',?)",email,name,password.encode(pass));audit(j,"CREATE_DOCTOR",email);return ok();
 }
 @GetMapping("/appointments") List<Map<String,Object>> appointments(@AuthenticationPrincipal Jwt j){
   String sql="SELECT a.id,a.patient_id,a.doctor_id,a.slot,a.reason,a.status,p.name AS patient,d.name AS doctor,d.specialty FROM appointments a JOIN patients p ON p.id=a.patient_id JOIN doctors d ON d.id=a.doctor_id";
   if(staff(j))return db.queryForList(sql+" ORDER BY a.slot DESC");
   if(role(j).equals("DOCTOR"))return db.queryForList(sql+" WHERE d.email=? ORDER BY a.slot DESC",j.getSubject());
   return db.queryForList(sql+" WHERE p.email=? ORDER BY a.slot DESC",j.getSubject());
 }
 @GetMapping("/slots") List<String> slots(@RequestParam long doctor,@RequestParam String date){LocalDate day=LocalDate.parse(date);var used=db.queryForList("SELECT active_slot FROM appointments WHERE doctor_id=? AND active_slot>=? AND active_slot<?",doctor,day.atStartOfDay(),day.plusDays(1).atStartOfDay());Set<LocalDateTime> busy=new HashSet<>();for(var r:used){Object t=r.get("active_slot");if(t instanceof java.sql.Timestamp ts)busy.add(ts.toLocalDateTime());else if(t instanceof LocalDateTime x)busy.add(x);}List<String> out=new ArrayList<>();for(int i=0;i<16;i++){var t=day.atTime(9,0).plusMinutes(30L*i);if(t.isAfter(AppointmentService.now())&&!busy.contains(t))out.add(t.toString());}return out;}
 @PostMapping("/appointments") Map<String,String> book(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){require(j,"ADMIN","RECEPTIONIST","PATIENT");appointments.book(role(j).equals("PATIENT")?ownPatient(j):id(b,"patient_id"),id(b,"doctor_id"),LocalDateTime.parse(str(b,"slot",40)),str(b,"reason",250),j.getSubject());return ok();}
 @PatchMapping("/appointments/{id}") Map<String,String> change(@AuthenticationPrincipal Jwt j,@PathVariable long id,@RequestBody Map<String,Object> b){appointments.change(id,str(b,"status",20),j.getSubject(),role(j));return ok();}
 @PatchMapping("/appointments/{id}/reschedule") Map<String,String> reschedule(@AuthenticationPrincipal Jwt j,@PathVariable long id,@RequestBody Map<String,Object> b){require(j,"ADMIN","RECEPTIONIST","PATIENT");appointments.reschedule(id,LocalDateTime.parse(str(b,"slot",40)),j.getSubject(),role(j));return ok();}
 @GetMapping("/records") @Transactional List<Map<String,Object>> records(@AuthenticationPrincipal Jwt j){
   require(j,"ADMIN","DOCTOR","PATIENT");audit(j,"VIEW_RECORDS","Medical records list");
   String sql="SELECT r.*,p.name AS patient,d.name AS doctor FROM records r JOIN patients p ON p.id=r.patient_id JOIN doctors d ON d.id=r.doctor_id";
   if(role(j).equals("ADMIN"))return db.queryForList(sql+" ORDER BY r.id DESC");
   if(role(j).equals("DOCTOR"))return db.queryForList(sql+" WHERE d.email=? ORDER BY r.id DESC",j.getSubject());
   return db.queryForList(sql+" WHERE p.email=? ORDER BY r.id DESC",j.getSubject());
 }
 @PostMapping("/records") @Transactional Map<String,String> record(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){
   require(j,"DOCTOR");long p=id(b,"patient_id"),d=ownDoctor(j);if(db.queryForObject("SELECT COUNT(*) FROM appointments WHERE patient_id=? AND doctor_id=? AND status<>'CANCELLED'",Long.class,p,d)==0)throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Patient is not assigned to you.");
   db.update("INSERT INTO records(patient_id,doctor_id,notes,prescription) VALUES(?,?,?,?)",p,d,str(b,"notes",2000),optional(b,"prescription",2000));audit(j,"CREATE_RECORD","Patient #"+p);return ok();
 }
 @GetMapping("/bills") List<Map<String,Object>> bills(@AuthenticationPrincipal Jwt j){require(j,"ADMIN","RECEPTIONIST","PATIENT");String sql="SELECT b.*,p.name AS patient FROM bills b JOIN patients p ON p.id=b.patient_id";return staff(j)?db.queryForList(sql+" ORDER BY b.id DESC"):db.queryForList(sql+" WHERE p.email=? ORDER BY b.id DESC",j.getSubject());}
 @PostMapping("/bills") @Transactional Map<String,String> bill(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){require(j,"ADMIN","RECEPTIONIST");BigDecimal amount=new BigDecimal(str(b,"amount",15));if(amount.signum()<=0||amount.scale()>2||amount.precision()>12)throw new IllegalArgumentException();db.update("INSERT INTO bills(patient_id,description,amount,status) VALUES(?,?,?,'UNPAID')",id(b,"patient_id"),str(b,"description",250),amount);audit(j,"CREATE_BILL","Billing entry");return ok();}
 @PatchMapping("/bills/{id}") @Transactional Map<String,String> pay(@AuthenticationPrincipal Jwt j,@PathVariable long id){require(j,"ADMIN","RECEPTIONIST");if(db.update("UPDATE bills SET status='PAID' WHERE id=? AND status='UNPAID'",id)!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Bill not found or already paid.");audit(j,"MARK_PAID","Bill #"+id);return ok();}
 @GetMapping("/medicines") List<Map<String,Object>> meds(@AuthenticationPrincipal Jwt j){require(j,"ADMIN","RECEPTIONIST");return db.queryForList("SELECT *, CASE WHEN quantity<=reorder_level THEN 'LOW STOCK' ELSE 'IN STOCK' END AS status FROM medicines ORDER BY id DESC");}
 @PostMapping("/medicines") @Transactional Map<String,String> med(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){require(j,"ADMIN");db.update("INSERT INTO medicines(name,quantity,reorder_level) VALUES(?,?,?)",str(b,"name",120),id(b,"quantity"),id(b,"reorder_level"));audit(j,"ADD_MEDICINE","Inventory");return ok();}
 @PatchMapping("/medicines/{id}") @Transactional Map<String,String> adjust(@AuthenticationPrincipal Jwt j,@PathVariable long id,@RequestBody Map<String,Object> b){require(j,"ADMIN");long qty=id(b,"quantity");if(qty<0)throw new IllegalArgumentException();if(db.update("UPDATE medicines SET quantity=? WHERE id=?",qty,id)!=1)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Medicine not found.");audit(j,"UPDATE_STOCK","Medicine #"+id);return ok();}
 @GetMapping("/beds") List<Map<String,Object>> beds(@AuthenticationPrincipal Jwt j){require(j,"ADMIN","RECEPTIONIST");return db.queryForList("SELECT b.*,p.name AS patient,CASE WHEN b.patient_id IS NULL THEN 'AVAILABLE' ELSE 'OCCUPIED' END AS status FROM beds b LEFT JOIN patients p ON p.id=b.patient_id ORDER BY b.code");}
 @PostMapping("/beds") @Transactional Map<String,String> addBed(@AuthenticationPrincipal Jwt j,@RequestBody Map<String,Object> b){require(j,"ADMIN");db.update("INSERT INTO beds(code,ward) VALUES(?,?)",str(b,"code",30),str(b,"ward",60));audit(j,"ADD_BED","New bed");return ok();}
 @PatchMapping("/beds/{id}") @Transactional Map<String,String> bed(@AuthenticationPrincipal Jwt j,@PathVariable long id,@RequestBody Map<String,Object> b){require(j,"ADMIN","RECEPTIONIST");boolean release=Boolean.TRUE.equals(b.get("release"));int n=release?db.update("UPDATE beds SET patient_id=NULL WHERE id=? AND patient_id IS NOT NULL",id):db.update("UPDATE beds SET patient_id=? WHERE id=? AND patient_id IS NULL",id(b,"patient_id"),id);if(n!=1)throw new ResponseStatusException(HttpStatus.CONFLICT,"Bed is unavailable or already released.");audit(j,release?"DISCHARGE":"ADMIT","Bed #"+id);return ok();}
 @GetMapping("/notifications") List<Map<String,Object>> notifications(@AuthenticationPrincipal Jwt j){return db.queryForList("SELECT id,message,created_at FROM notifications WHERE recipient=? ORDER BY id DESC",j.getSubject());}
 @GetMapping("/audit") List<Map<String,Object>> audit(@AuthenticationPrincipal Jwt j){require(j,"ADMIN");return db.queryForList("SELECT * FROM audit_logs ORDER BY id DESC LIMIT 200");}
 private static final Map<String,String> FAQ=Map.of("appointments doctor booking schedule cancel","Appointments are available from 09:00 to 17:00 IST in 30-minute slots. Use Appointments to book or cancel a reservation.","billing payment invoice cost","The billing tab shows recorded consultation and hospital bills. Payments are recorded by the front desk; online payments are not supported.","records reports prescriptions privacy","Patients can view their own records. Doctors can add records for patients assigned through appointments. Receptionists cannot read clinical notes.","beds admission discharge ward","The front desk manages admission, bed assignment and discharge in the Beds tab.","pharmacy medicine inventory","The inventory screen shows current medicine stock and low-stock alerts for staff.","hours contact facility","MediCore is a fictional hospital management demo. Scheduling hours are 09:00–17:00 IST.");
 @PostMapping("/assistant") Map<String,Object> assistant(@RequestBody Map<String,Object> b){
   String q=str(b,"question",300);Set<String> words=new HashSet<>(Arrays.asList(q.toLowerCase(Locale.ROOT).split("[^a-z]+")));var hits=FAQ.entrySet().stream().map(e->Map.entry(e,Arrays.stream(e.getKey().split(" ")).filter(words::contains).count())).filter(x->x.getValue()>0).sorted(Map.Entry.<Map.Entry<String,String>,Long>comparingByValue().reversed()).limit(2).map(x->x.getKey().getValue()).toList();
   if(hits.isEmpty())return Map.of("answer","I can help with MediCore appointments, billing, records, bed assignment and inventory. I cannot give medical advice or access patient information.","sources",List.of(),"mode","FAQ");
   String answer=String.join("\n",hits);String mode="FAQ retrieval";
   if(!aiKey.equals("disabled")&&!aiKey.isBlank()){try{String result=ai.prompt().system("You are a fictional hospital software help assistant. Use only the provided FAQ context; never provide medical advice or patient information. If unsupported, say you do not know. Context: "+answer).user(q).call().content();if(result!=null&&!result.isBlank()){answer=result;mode="Spring AI + FAQ retrieval";}}catch(Exception ignored){mode="FAQ retrieval (AI unavailable)";}}
   return Map.of("answer",answer,"sources",hits,"mode",mode);
 }
}
