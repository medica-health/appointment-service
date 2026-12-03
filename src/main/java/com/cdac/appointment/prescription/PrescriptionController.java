package com.cdac.appointment.prescription;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Prescriptions (FR-RX-1, 2, 3; UC-8). Medical data: only the patient, their treating doctor(s) and
 * admins may read it; anyone else gets 404 (NFR-SEC-4, 7). Every read is audited (FR-ADM-3).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Who</th><th>FR</th></tr>
 *   <tr><td>GET /api/appointments/{id}/prescription</td><td>the patient, the doctor, ADMIN</td><td>FR-RX-1, 2</td></tr>
 *   <tr><td>PUT /api/appointments/{id}/prescription</td><td>the appointment's DOCTOR</td><td>FR-RX-1</td></tr>
 *   <tr><td>GET /api/prescriptions?patientId=&amp;page=&amp;size=</td><td>PATIENT (own); DOCTOR (patients they treated)</td><td>FR-RX-2, 3</td></tr>
 *   <tr><td>GET /api/prescriptions/{id}</td><td>the patient, the doctor, ADMIN (view / print)</td><td>FR-RX-2</td></tr>
 * </table>
 */
@RestController
public class PrescriptionController {

    /** TODO: access check as in the class doc; 404 if the appointment or prescription doesn't exist. */
    @GetMapping("/api/appointments/{appointmentId}/prescription")
    public ApiResponse<PrescriptionResponse> forAppointment(@AuthenticationPrincipal Jwt jwt,
                                                            @PathVariable UUID appointmentId) {
        throw ApiException.notImplemented("FR-RX-1, FR-RX-2");
    }

    /**
     * TODO (create or replace):
     * <ol>
     *   <li>Lock the appointment; 404 unless the caller is its doctor.</li>
     *   <li>Status must be CHECKED_IN (write) or COMPLETED (edit) (FR-RX-1), else 409
     *       "A prescription can only be written once the patient has checked in".</li>
     *   <li>Upsert by {@code appointmentId}; replace the items, numbering {@code position} 0..n-1.</li>
     *   <li>Audit "PRESCRIPTION_WRITTEN". Optionally notify the patient (PRESCRIPTION_READY).</li>
     * </ol>
     */
    @PutMapping("/api/appointments/{appointmentId}/prescription")
    @PreAuthorize("hasRole('DOCTOR')")
    public ApiResponse<PrescriptionResponse> write(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID appointmentId,
                                                   @Valid @RequestBody PrescriptionRequest request) {
        throw ApiException.notImplemented("FR-RX-1");
    }

    /**
     * TODO: PATIENT → own, newest first ({@code patientId} ignored). DOCTOR → {@code patientId} required,
     * only if {@code AppointmentRepository.hasTreated(me, patientId)} else 404, and only prescriptions this
     * doctor wrote unless the product decides treating doctors see all (FR-RX-3 says "history of patients
     * they treated": confirm with the team).
     */
    @GetMapping("/api/prescriptions")
    @PreAuthorize("hasAnyRole('PATIENT', 'DOCTOR', 'ADMIN')")
    public ApiResponse<PageResponse<PrescriptionResponse>> list(@AuthenticationPrincipal Jwt jwt,
                                                                @RequestParam(required = false) UUID patientId,
                                                                @PageableDefault(size = 20) Pageable pageable) {
        throw ApiException.notImplemented("FR-RX-2, FR-RX-3");
    }

    /** TODO: 404 unless the caller is the patient, the prescribing doctor, a treating doctor, or ADMIN. */
    @GetMapping("/api/prescriptions/{id}")
    public ApiResponse<PrescriptionResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        throw ApiException.notImplemented("FR-RX-2");
    }

    public record PrescriptionRequest(
            @NotBlank @Size(max = 2000) String diagnosis,
            @Size(max = 4000) String notes,
            @Size(max = 4000) String advice,
            @Future LocalDate followUpDate,
            @NotEmpty @Size(max = 30) List<@Valid ItemRequest> items) {
    }

    public record ItemRequest(
            @NotBlank @Size(max = 200) String medicine,
            @NotBlank @Size(max = 100) String dosage,       // e.g. "500 mg"
            @NotBlank @Size(max = 100) String frequency,    // e.g. "1-0-1"
            @NotBlank @Size(max = 100) String duration,     // e.g. "5 days"
            @Size(max = 500) String instructions) {
    }

    public record PrescriptionResponse(UUID id, UUID appointmentId, UUID doctorId, String doctorName, UUID patientId,
                                       String patientName, String diagnosis, String notes, String advice,
                                       LocalDate followUpDate, List<ItemRequest> items, Instant createdAt) {
    }
}
