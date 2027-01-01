package com.medicore;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

class AppointmentServiceTest {

    private JdbcTemplate db;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        db = mock(JdbcTemplate.class);
        service = new AppointmentService(db);
    }

    @Test
    void bookingRejectsPastAppointmentSlots() {
        LocalDateTime past = LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
                .minusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0);

        assertThrows(ResponseStatusException.class,
                () -> service.book(1L, 1L, past, "Consultation", "test-user"));
        verifyNoInteractions(db);
    }

    @Test
    void bookingRejectsSlotsOutsideHospitalHours() {
        LocalDateTime outsideHours = LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
                .plusDays(1).withHour(8).withMinute(30).withSecond(0).withNano(0);

        assertThrows(ResponseStatusException.class,
                () -> service.book(1L, 1L, outsideHours, "Consultation", "test-user"));
        verifyNoInteractions(db);
    }

    @Test
    void bookingRejectsNonThirtyMinuteSlots() {
        LocalDateTime invalidSlot = LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
                .plusDays(1).withHour(10).withMinute(15).withSecond(0).withNano(0);

        assertThrows(ResponseStatusException.class,
                () -> service.book(1L, 1L, invalidSlot, "Consultation", "test-user"));
        verifyNoInteractions(db);
    }
}
