package com.laundromat.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Component
public class NotificationClient {

    public record Notification(Long id, String type, String message, String createdAt) {}

    private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

    private final RestClient client;

    public NotificationClient(@Value("${app.notifications.url}") String baseUrl,
                              @Value("${app.notifications.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);   // fail fast: a down service must not hang the request
        factory.setReadTimeout(3000);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .defaultHeader("X-Internal-Token", token).build();
    }

    public List<Notification> forUser(long userId) {
        try {
            List<Notification> body = client.get().uri("/internal/notifications?userId={id}", userId)
                    .retrieve().body(new ParameterizedTypeReference<List<Notification>>() {});
            return body == null ? List.of() : body;
        } catch (RestClientException e) {
            log.warn("Notification service unavailable: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Notifications are temporarily unavailable");
        }
    }
}
