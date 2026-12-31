package com.medicore;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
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
}
