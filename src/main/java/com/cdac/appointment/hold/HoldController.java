package com.cdac.appointment.hold;

import com.cdac.appointment.client.ClinicDoctorClient;
import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.hold.SlotHoldService.CurrentHold;
import com.cdac.appointment.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.UUID;

/**
 * Slot holds under {@code /api/appointments/holds} (FR-APT-4, SRS 8.3), PATIENT or RECEPTIONIST.
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Purpose</th></tr>
 *   <tr><td>POST /api/appointments/holds {@code { doctorId, clinicId, startAt }}</td>
 *       <td>Hold a slot; 409 "Another patient is holding this slot" with heldUntil; 503 if Redis is down</td></tr>
 *   <tr><td>GET /api/appointments/holds/me</td><td>The caller's current hold (or null)</td></tr>
 *   <tr><td>DELETE /api/appointments/holds/{holdId}</td><td>Release it</td></tr>
 * </table>
 * Creating holds is rate-limited to 30 a minute per user (TODO: a Redis counter, or the gateway's limiter).
 */
@RestController
@RequestMapping("/api/appointments/holds")
@PreAuthorize("hasAnyRole('PATIENT', 'RECEPTIONIST')")
public class HoldController {

    private final SlotHoldService holds;
    private final ClinicDoctorClient clinicDoctor;

    public HoldController(SlotHoldService holds, ClinicDoctorClient clinicDoctor) {
        this.holds = holds;
        this.clinicDoctor = clinicDoctor;
    }

    /**
     * TODO before calling {@code holds.hold}: the same checks as a booking (SRS 8.3): a receptionist must be
     * assigned to the doctor; {@code clinicDoctor.resolveSlot(...)} (pass 400/404/409 through); and the slot
     * must not overlap an active appointment ({@code AppointmentRepository.findActiveOverlapping}) → 409.
     * Then hold the resolved {@code [startAt, endAt)}: conflict → 409 with {@code { heldUntil }}; else 201.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<HoldResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HoldRequest request) {
        throw ApiException.notImplemented("FR-APT-4");
    }

    @GetMapping("/me")
    public ApiResponse<CurrentHold> mine(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok("Current hold", holds.current(CurrentUser.from(jwt).id()).orElse(null));
    }

    @DeleteMapping("/{holdId}")
    public ApiResponse<Void> release(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID holdId) {
        if (!holds.release(CurrentUser.from(jwt).id(), holdId)) {
            throw ApiException.notFound("Hold not found");
        }
        return ApiResponse.ok("Hold released", null);
    }

    @ExceptionHandler(SlotHoldService.HoldUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> unavailable(SlotHoldService.HoldUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(e.getMessage(), null));
    }

    public record HoldRequest(@NotNull UUID doctorId, @NotNull UUID clinicId, @NotNull Instant startAt) {
    }

    public record HoldResponse(UUID holdId, UUID doctorId, UUID clinicId, Instant startAt, Instant endAt,
                               Instant expiresAt) {
    }
}
