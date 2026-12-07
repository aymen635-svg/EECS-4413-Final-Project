package com.laundromat.notifications;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;

/** Internal API: only the core application (holding the shared token) may call it. */
@RestController
@RequestMapping("/internal/notifications")
public class NotificationController {

    public record NotificationView(Long id, String type, String message, Instant createdAt) {
        static NotificationView from(Notification n) {
            return new NotificationView(n.getId(), n.getType(), n.getMessage(), n.getCreatedAt());
        }
    }

    private final NotificationRepository repository;
    private final byte[] token;

    public NotificationController(NotificationRepository repository, @Value("${app.internal-token}") String token) {
        this.repository = repository;
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping
    public List<NotificationView> forUser(@RequestParam Long userId, @RequestHeader(value = "X-Internal-Token", required = false) String supplied) {
        if (supplied == null || !MessageDigest.isEqual(token, supplied.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid internal token");
        }
        return repository.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream().map(NotificationView::from).toList();
    }
}

