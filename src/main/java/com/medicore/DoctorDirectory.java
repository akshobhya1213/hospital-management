package com.medicore;
import java.util.*;
import org.springframework.cache.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
@Service
class DoctorDirectory {
 private final JdbcTemplate db;
 DoctorDirectory(JdbcTemplate db){this.db=db;}
 @Cacheable("doctors") public List<Map<String,Object>> list(){return db.queryForList("SELECT id,name,specialty,hours FROM doctors ORDER BY name");}
}
