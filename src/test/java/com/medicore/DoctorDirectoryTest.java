package com.medicore;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DoctorDirectoryTest {
    private static final String SQL = "SELECT id,name,specialty,hours FROM doctors ORDER BY name";
    private static final List<Map<String,Object>> FIRST = List.of(
        Map.of("id", 1L, "name", "Dr. Example", "specialty", "General Medicine", "hours", "09:00–17:00"));

    @Test
    void directoryReturnsPublicFieldsSortedByName() {
        JdbcTemplate db = mock(JdbcTemplate.class);
        when(db.queryForList(SQL)).thenReturn(FIRST);
        assertEquals(FIRST, new DoctorDirectory(db).list());
        verify(db).queryForList(SQL);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableCaching(proxyTargetClass = true)
    static class CacheTestConfig {
        @Bean JdbcTemplate jdbcTemplate() { return mock(JdbcTemplate.class); }
        @Bean CacheManager cacheManager() { return new ConcurrentMapCacheManager("doctors"); }
        @Bean DoctorDirectory doctorDirectory(JdbcTemplate db) { return new DoctorDirectory(db); }
    }

    @Test
    void repeatedDirectoryReadsUseCache() {
        try (var context = new AnnotationConfigApplicationContext(CacheTestConfig.class)) {
            var db = context.getBean(JdbcTemplate.class);
            var directory = context.getBean(DoctorDirectory.class);
            when(db.queryForList(SQL)).thenReturn(FIRST);

            assertEquals(FIRST, directory.list());
            assertEquals(FIRST, directory.list());
            verify(db, times(1)).queryForList(SQL);
        }
    }
}
