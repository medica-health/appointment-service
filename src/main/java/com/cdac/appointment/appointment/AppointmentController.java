package com.cdac.appointment.appointment;

import com.cdac.appointment.appointment.AppointmentDtos.AppointmentQuery;
import com.cdac.appointment.appointment.AppointmentDtos.AppointmentResponse;
import com.cdac.appointment.appointment.AppointmentDtos.BookRequest;
import com.cdac.appointment.appointment.AppointmentDtos.CancelRequest;
import com.cdac.appointment.appointment.AppointmentDtos.RescheduleRequest;
import com.cdac.appointment.appointment.AppointmentDtos.StatusChangeRequest;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.common.PageResponse;
import com.cdac.appointment.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Appointments under {@code /api/appointments} (design 9.6).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Who</th><th>FR</th></tr>
 *   <tr><td>POST /api/appointments</td><td>PATIENT, RECEPTIONIST, ADMIN</td><td>FR-APT-1, 2, 3</td></tr>
 *   <tr><td>GET /api/appointments?status=&amp;from=&amp;to=&amp;doctorId=&amp;page=&amp;size=</td><td>all roles, scoped</td><td>FR-APT-8, 9</td></tr>
 *   <tr><td>GET /api/appointments/{id}</td><td>participants, assigned staff, admin</td><td>FR-APT-8</td></tr>
 *   <tr><td>PATCH /api/appointments/{id}/status</td><td>DOCTOR, RECEPTIONIST, ADMIN</td><td>FR-APT-5, 7</td></tr>
 *   <tr><td>POST /api/appointments/{id}/cancel</td><td>all roles</td><td>FR-APT-6</td></tr>
 *   <tr><td>POST /api/appointments/{id}/reschedule</td><td>PATIENT, RECEPTIONIST, ADMIN</td><td>FR-APT-6</td></tr>
 * </table>
 *
 * Also under {@code /api/appointments}: {@code holds} (HoldController), {@code dashboard}
 * (DashboardController), {@code {id}/prescription} (PrescriptionController), {@code {id}/review} and
 * {@code reviews} (ReviewController), {@code records} (RecordController) and {@code admin/**}.
 */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT', 'RECEPTIONIST', 'ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AppointmentResponse> book(@AuthenticationPrincipal Jwt jwt,
                                                 @Valid @RequestBody BookRequest request) {
        return ApiResponse.ok("Appointment booked", service.book(CurrentUser.from(jwt), request));
    }

    @GetMapping
    public ApiResponse<PageResponse<AppointmentResponse>> list(@AuthenticationPrincipal Jwt jwt, AppointmentQuery query) {
        return ApiResponse.ok("Appointments", service.list(CurrentUser.from(jwt), query));
    }

    @GetMapping("/{id}")
    public ApiResponse<AppointmentResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return ApiResponse.ok("Appointment", service.get(CurrentUser.from(jwt), id));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('DOCTOR', 'RECEPTIONIST', 'ADMIN')")
    public ApiResponse<AppointmentResponse> changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                         @Valid @RequestBody StatusChangeRequest request) {
        return ApiResponse.ok("Status updated", service.changeStatus(CurrentUser.from(jwt), id, request));
    }

    @PostMapping("/{id}/cancel")
    public ApiResponse<AppointmentResponse> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                   @Valid @RequestBody CancelRequest request) {
        return ApiResponse.ok("Appointment cancelled", service.cancel(CurrentUser.from(jwt), id, request));
    }

    @PostMapping("/{id}/reschedule")
    @PreAuthorize("hasAnyRole('PATIENT', 'RECEPTIONIST', 'ADMIN')")
    public ApiResponse<AppointmentResponse> reschedule(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                                       @Valid @RequestBody RescheduleRequest request) {
        return ApiResponse.ok("Appointment rescheduled", service.reschedule(CurrentUser.from(jwt), id, request));
    }
}
