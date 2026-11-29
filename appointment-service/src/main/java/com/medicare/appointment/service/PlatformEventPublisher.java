package com.medicare.appointment.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.Map;

@Component
public class PlatformEventPublisher {
    @Value("${platform-events.notification-url:http://localhost:8088}") private String notificationUrl;
    @Value("${platform-events.analytics-url:http://localhost:8089}") private String analyticsUrl;
    @Value("${platform-events.notification-key:}") private String notificationKey;
    @Value("${platform-events.analytics-key:}") private String analyticsKey;
    private final RestClient client = RestClient.create();

    public void appointmentEvent(String eventType, String email, String message) {
        postEvent(eventType, email, "appointment-service");
        if (notificationKey != null && !notificationKey.isBlank()) {
            try { client.post().uri(notificationUrl + "/api/notifications")
                    .header("X-Internal-Key", notificationKey)
                    .body(Map.of("recipientEmail", email, "title", "Appointment update", "message", message, "category", "APPOINTMENT"))
                    .retrieve().toBodilessEntity(); } catch (Exception ignored) { }
        }
    }
    private void postEvent(String type, String actor, String source) {
        if (analyticsKey == null || analyticsKey.isBlank()) return;
        try { client.post().uri(analyticsUrl + "/api/analytics/events")
                .header("X-Internal-Key", analyticsKey)
                .body(Map.of("eventType", type, "actor", actor, "source", source))
                .retrieve().toBodilessEntity(); } catch (Exception ignored) { }
    }
}
