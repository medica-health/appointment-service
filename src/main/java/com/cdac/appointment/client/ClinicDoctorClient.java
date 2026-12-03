package com.cdac.appointment.client;

import com.cdac.appointment.common.ApiException;
import com.cdac.appointment.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Calls clinic-doctor-service, which owns <i>when a doctor can be seen</i> (SRS 8.7).
 *
 * <p>Contract (clinic-doctor-service, {@code internal/InternalClinicController}):
 * <ul>
 *   <li>{@code POST /api/internal/slots/resolve} {@code { doctorId, clinicId, startAt }} → {@link ResolvedSlot},
 *       or 400/404/409 with the user-facing message</li>
 *   <li>{@code GET  /api/internal/clinics/{id}} → name, address, timezone, lat/lng</li>
 *   <li>{@code PUT  /api/internal/doctors/{id}/rating} {@code { avgRating, ratingCount }}</li>
 * </ul>
 */
@Component
public class ClinicDoctorClient {

    private final RestClient http;

    public ClinicDoctorClient(InternalClients clients, @Value("${app.services.clinic-doctor-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    /**
     * SRS 8.5 steps 3-7. A 4xx from clinic-doctor-service is rethrown as an {@link ApiException} with the same
     * status and message, so the patient sees e.g. "This is not one of the doctor's available slots".
     * Any other failure is 503: never book without validating the slot.
     */
    public ResolvedSlot resolveSlot(UUID doctorId, UUID clinicId, Instant startAt) {
        try {
            ApiResponse<ResolvedSlot> body = http.post().uri("/api/internal/slots/resolve")
                    .body(Map.of("doctorId", doctorId, "clinicId", clinicId, "startAt", startAt))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() { });
            if (body == null || body.data() == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Booking is temporarily unavailable");
            }
            return body.data();
        } catch (HttpClientErrorException e) {
            ApiResponse<?> err = e.getResponseBodyAs(ApiResponse.class);
            throw new ApiException(HttpStatus.valueOf(e.getStatusCode().value()),
                    err != null && err.message() != null ? err.message() : "Slot not available");
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Booking is temporarily unavailable");
        }
    }

    public void updateRating(UUID doctorId, BigDecimal avgRating, long ratingCount) {
        http.put().uri("/api/internal/doctors/{id}/rating", doctorId)
                .body(Map.of("avgRating", avgRating, "ratingCount", ratingCount))
                .retrieve()
                .toBodilessEntity();
    }

    public record ResolvedSlot(UUID doctorId, UUID clinicId, Instant startAt, Instant endAt, String clinicTimezone) {
    }
}
