package com.cdac.appointment.client;

import com.cdac.appointment.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calls user-service, which owns receptionist-to-doctor assignments (FR-APT-2, 9, 10).
 * Contract: {@code GET /api/internal/assignments/check?receptionistId=&doctorId=} → {@code { assigned }};
 * {@code GET /api/internal/receptionists/{id}/doctors} → doctor ids.
 */
@Component
public class UserServiceClient {

    private final RestClient http;

    public UserServiceClient(InternalClients clients, @Value("${app.services.user-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public boolean isAssigned(UUID receptionistId, UUID doctorId) {
        ApiResponse<Map<String, Boolean>> body = http.get()
                .uri("/api/internal/assignments/check?receptionistId={r}&doctorId={d}", receptionistId, doctorId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        return body != null && body.data() != null && Boolean.TRUE.equals(body.data().get("assigned"));
    }

    public List<UUID> doctorsOf(UUID receptionistId) {
        ApiResponse<List<UUID>> body = http.get().uri("/api/internal/receptionists/{id}/doctors", receptionistId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        return body == null || body.data() == null ? List.of() : body.data();
    }
}
