package com.cdac.appointment.appointment;

import com.cdac.appointment.appointment.AppointmentDtos.DoctorDashboard;
import com.cdac.appointment.appointment.AppointmentDtos.FrontDeskDashboard;
import com.cdac.appointment.appointment.AppointmentDtos.PatientDashboard;
import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Role dashboards under {@code /api/appointments/dashboard}. Each one is a handful of queries on this
 * schema, with names filled from auth- and clinic-doctor-service in one batch call each.
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Who</th><th>FR</th></tr>
 *   <tr><td>GET /api/appointments/dashboard/patient</td><td>PATIENT</td><td>FR-PAT-3</td></tr>
 *   <tr><td>GET /api/appointments/dashboard/doctor</td><td>DOCTOR</td><td>FR-ADM-4</td></tr>
 *   <tr><td>GET /api/appointments/dashboard/front-desk</td><td>RECEPTIONIST</td><td>FR-APT-9, FR-ADM-4</td></tr>
 * </table>
 */
@RestController
@RequestMapping("/api/appointments/dashboard")
public class DashboardController {

    /**
     * TODO: next appointment (earliest active in the future), five upcoming, five most recent
     * prescriptions, and COMPLETED visits without a review (awaiting review).
     */
    @GetMapping("/patient")
    @PreAuthorize("hasRole('PATIENT')")
    public ApiResponse<PatientDashboard> patient(@AuthenticationPrincipal Jwt jwt) {
        throw ApiException.notImplemented("FR-PAT-3");
    }

    /**
     * TODO: today's queue in the doctor's clinic time zone(s), ordered by start; this week's counts by
     * status. The verification banner comes from clinic-doctor-service ({@code /api/doctors/me/profile}).
     */
    @GetMapping("/doctor")
    @PreAuthorize("hasRole('DOCTOR')")
    public ApiResponse<DoctorDashboard> doctor(@AuthenticationPrincipal Jwt jwt) {
        throw ApiException.notImplemented("FR-ADM-4");
    }

    /**
     * TODO: today's appointments across the receptionist's assigned doctors ({@code users.doctorsOf}),
     * each with {@code allowedActions} (check-in from 60 min before start, no-show after start).
     */
    @GetMapping("/front-desk")
    @PreAuthorize("hasRole('RECEPTIONIST')")
    public ApiResponse<FrontDeskDashboard> frontDesk(@AuthenticationPrincipal Jwt jwt) {
        throw ApiException.notImplemented("FR-APT-9");
    }
}
