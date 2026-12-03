package com.cdac.appointment.appointment;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * This service's part of the admin overview (FR-ADM-1, 2): {@code GET /api/appointments/admin/stats},
 * ADMIN only. The BFF merges it with clinic-doctor-service's {@code /api/doctors/admin/stats} and
 * auth-service's user counts.
 */
@RestController
@RequestMapping("/api/appointments/admin/stats")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAppointmentStatsController {

    /**
     * TODO:
     * <ul>
     *   <li>appointmentsToday: active appointments starting today (Asia/Kolkata day boundaries)</li>
     *   <li>perDay: {@code date_trunc('day', start_at AT TIME ZONE 'Asia/Kolkata')} counts for the last 30 days</li>
     *   <li>byStatus: counts per status over the same 30 days</li>
     * </ul>
     */
    @GetMapping
    public ApiResponse<AppointmentStats> stats() {
        throw ApiException.notImplemented("FR-ADM-1, FR-ADM-2");
    }

    public record AppointmentStats(long appointmentsToday, List<DayCount> perDay, Map<AppointmentStatus, Long> byStatus) {
    }

    public record DayCount(LocalDate date, long appointments) {
    }
}
