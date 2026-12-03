package com.cdac.appointment.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Asks notification-service to send a booking message (FR-NOT-1, 2). Call it after commit.
 *
 * <p>Contract: {@code POST /api/internal/notifications} {@code { type, userId, appointmentId, data }} → 202.
 * Types sent from here: APPOINTMENT_BOOKED, APPOINTMENT_CANCELLED, APPOINTMENT_RESCHEDULED.
 * {@code data} carries what the template needs: doctorName, clinicName, clinicAddress, startAt,
 * clinicTimezone, cancelReason. notification-service chooses email or SMS and logs the result.
 *
 * <p>Fire-and-forget: a failure is logged and never undoes the booking (SRS 8.5, NFR-REL-2).
 */
@Component
public class NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestClient http;

    public NotificationClient(InternalClients clients, @Value("${app.services.notification-url}") String baseUrl) {
        this.http = clients.forService(baseUrl);
    }

    public void send(String type, UUID userId, UUID appointmentId, Map<String, Object> data) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put("userId", userId);
        body.put("appointmentId", appointmentId);
        body.put("data", data);
        try {
            http.post().uri("/api/internal/notifications").body(body).retrieve().toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Notification {} for appointment {} not sent: {}", type, appointmentId, e.getMessage());
        }
    }
}
