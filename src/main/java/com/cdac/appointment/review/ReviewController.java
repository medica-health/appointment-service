package com.cdac.appointment.review;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import com.cdac.appointment.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/**
 * Reviews (FR-REV-1, 2, 3; UC-9).
 *
 * <table>
 *   <caption>Endpoints</caption>
 *   <tr><th>Method and path</th><th>Who</th></tr>
 *   <tr><td>POST /api/appointments/{id}/review</td><td>the appointment's PATIENT, once, after COMPLETED</td></tr>
 *   <tr><td>GET /api/appointments/reviews?doctorId=&amp;page=&amp;size=</td><td>public (doctor profile page)</td></tr>
 *   <tr><td>DELETE /api/appointments/admin/reviews/{reviewId}</td><td>ADMIN (abusive reviews)</td></tr>
 * </table>
 * After an add or delete commits: {@code ratingOf(doctorId)} → {@code ClinicDoctorClient.updateRating}
 * (FR-REV-2). If that call fails, log it; a nightly job (or the next review) corrects the figure.
 */
@RestController
public class ReviewController {

    /**
     * TODO: 404 unless the caller is the appointment's patient; 409 "You can only review a completed visit"
     * unless COMPLETED; 409 "You have already reviewed this visit" if {@code existsByAppointmentId} (the
     * UNIQUE constraint is the final guard). Save; update the doctor's rating after commit; audit. 201.
     */
    @PostMapping("/api/appointments/{appointmentId}/review")
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ReviewResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID appointmentId,
                                              @Valid @RequestBody ReviewRequest request) {
        throw ApiException.notImplemented("FR-REV-1");
    }

    /**
     * TODO: page {@code findByDoctorIdOrderByCreatedAtDesc}; reviewer names from auth-service, shortened to
     * first name plus last initial ("Rahul S.", FR-REV-2). Never return the patient's id or email.
     */
    @GetMapping("/api/appointments/reviews")
    public ApiResponse<PageResponse<ReviewResponse>> forDoctor(@RequestParam UUID doctorId,
                                                               @PageableDefault(size = 10) Pageable pageable) {
        throw ApiException.notImplemented("FR-DOC-7, FR-REV-2");
    }

    /** TODO: 404 if missing; delete; update the doctor's rating after commit; audit "REVIEW_DELETED" (FR-REV-3). */
    @DeleteMapping("/api/appointments/admin/reviews/{reviewId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID reviewId) {
        throw ApiException.notImplemented("FR-REV-3");
    }

    public record ReviewRequest(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 2000) String comment) {
    }

    /** {@code reviewerName} is already shortened ("Rahul S."). */
    public record ReviewResponse(UUID id, String reviewerName, int rating, String comment, Instant createdAt) {
    }
}
