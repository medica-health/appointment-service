package com.cdac.appointment.client;

import com.cdac.appointment.common.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Calls auth-service's internal user directory: patient and doctor names, roles and enabled flags.
 * Contract: {@code GET /api/internal/users/{id}}, {@code POST /api/internal/users/batch} {@code { ids }}.
 */
@Component
public class AuthServiceClient {

    private final RestClient http;

    public AuthServiceClient(InternalClients clients, @Value("${app.services.auth-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public Optional<UserSummary> findUser(UUID id) {
        ApiResponse<UserSummary> body = http.get().uri("/api/internal/users/{id}", id)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, (req, res) -> { })
                .body(new ParameterizedTypeReference<>() { });
        return Optional.ofNullable(body).map(ApiResponse::data);
    }

    public List<UserSummary> findUsers(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        ApiResponse<List<UserSummary>> body = http.post().uri("/api/internal/users/batch")
                .body(new BatchRequest(List.copyOf(ids)))
                .retrieve()
                .body(new ParameterizedTypeReference<>() { });
        return body == null || body.data() == null ? List.of() : body.data();
    }

    public record UserSummary(UUID id, String email, String fullName, String phone, String role,
                              boolean enabled, boolean emailVerified) {
    }

    record BatchRequest(List<UUID> ids) {
    }
}
