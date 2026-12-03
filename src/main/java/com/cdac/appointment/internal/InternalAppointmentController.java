package com.cdac.appointment.internal;

import com.cdac.appointment.appointment.Appointment;
import com.cdac.appointment.appointment.AppointmentRepository;
import com.cdac.appointment.audit.AuditService;
import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service-to-service endpoints ({@code X-Api-Key} required; never routed by the gateway). Read-only
 * queries on this schema are implemented; they are what the other services' clients call.
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Called by</th></tr>
 *   <tr><td>GET /api/internal/appointments/busy?doctorId=&amp;from=&amp;to=</td><td>clinic-doctor-service (free slots, SRS 8.7)</td></tr>
 *   <tr><td>GET /api/internal/appointments/active?doctorId=&amp;from=&amp;to=</td><td>clinic-doctor-service (time-off conflicts)</td></tr>
 *   <tr><td>GET /api/internal/appointments/upcoming-exists?doctorId=&amp;clinicId=</td><td>clinic-doctor-service (unlink check)</td></tr>
 *   <tr><td>GET /api/internal/appointments/treated?doctorId=&amp;patientId=</td><td>user-service (FR-RX-3)</td></tr>
 *   <tr><td>GET /api/internal/appointments/treated-patients?doctorId=</td><td>user-service (FR-RX-3)</td></tr>
 *   <tr><td>GET /api/internal/appointments/due-reminders?from=&amp;to=</td><td>notification-service reminder job (FR-NOT-3)</td></tr>
 *   <tr><td>POST /api/internal/appointments/{id}/reminder-sent</td><td>notification-service after a reminder</td></tr>
 *   <tr><td>POST /api/internal/audit</td><td>every service (FR-ADM-3)</td></tr>
 * </table>
 */
@RestController
@RequestMapping("/api/internal")
public class InternalAppointmentController {

    private final AppointmentRepository appointments;
    private final AuditService audit;

    public InternalAppointmentController(AppointmentRepository appointments, AuditService audit) {
        this.appointments = appointments;
        this.audit = audit;
    }

    @GetMapping("/appointments/busy")
    public ApiResponse<List<Range>> busy(@RequestParam UUID doctorId,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ApiResponse.ok("Busy ranges", appointments.findActiveOverlapping(doctorId, from, to).stream()
                .map(a -> new Range(a.getStartAt(), a.getEndAt())).toList());
    }

    @GetMapping("/appointments/active")
    public ApiResponse<List<ActiveAppointment>> active(@RequestParam UUID doctorId,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ApiResponse.ok("Active appointments", appointments.findActiveOverlapping(doctorId, from, to).stream()
                .map(ActiveAppointment::of).toList());
    }

    @GetMapping("/appointments/upcoming-exists")
    public ApiResponse<Map<String, Boolean>> upcomingExists(@RequestParam UUID doctorId, @RequestParam UUID clinicId) {
        return ApiResponse.ok("Upcoming", Map.of("exists", appointments.existsUpcomingAt(doctorId, clinicId, Instant.now())));
    }

    @GetMapping("/appointments/treated")
    public ApiResponse<Map<String, Boolean>> treated(@RequestParam UUID doctorId, @RequestParam UUID patientId) {
        return ApiResponse.ok("Treated", Map.of("treated", appointments.hasTreated(doctorId, patientId)));
    }

    @GetMapping("/appointments/treated-patients")
    public ApiResponse<List<UUID>> treatedPatients(@RequestParam UUID doctorId) {
        return ApiResponse.ok("Treated patients", appointments.treatedPatientIds(doctorId));
    }

    /** Active appointments starting in {@code [from, to)} that haven't had a reminder (FR-NOT-3). */
    @GetMapping("/appointments/due-reminders")
    public ApiResponse<List<ActiveAppointment>> dueReminders(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ApiResponse.ok("Due reminders", appointments.findDueReminders(from, to).stream()
                .map(ActiveAppointment::of).toList());
    }

    /**
     * TODO: set {@code reminderSentAt = now} only if still null and the appointment is still BOOKED/CONFIRMED
     * (a reschedule in between clears it). 404 if missing. Idempotent.
     */
    @PostMapping("/appointments/{id}/reminder-sent")
    @Transactional
    public ApiResponse<Void> reminderSent(@PathVariable UUID id) {
        throw ApiException.notImplemented("FR-NOT-3");
    }

    @PostMapping("/audit")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> audit(@Valid @RequestBody AuditRequest request) {
        audit.record(request.actorId(), request.actorRole(), request.action(), request.entityType(),
                request.entityId(), request.sourceService(), request.details());
        return ApiResponse.ok("Recorded", null);
    }

    public record Range(Instant start, Instant end) {
    }

    public record ActiveAppointment(UUID id, UUID patientId, UUID doctorId, UUID clinicId, Instant startAt,
                                    Instant endAt, String status) {
        static ActiveAppointment of(Appointment a) {
            return new ActiveAppointment(a.getId(), a.getPatientId(), a.getDoctorId(), a.getClinicId(),
                    a.getStartAt(), a.getEndAt(), a.getStatus().name());
        }
    }

    public record AuditRequest(UUID actorId, @Size(max = 20) String actorRole, @NotBlank @Size(max = 60) String action,
                               @NotBlank @Size(max = 40) String entityType, @Size(max = 64) String entityId,
                               @NotBlank @Size(max = 40) String sourceService, Map<String, Object> details) {
    }
}
