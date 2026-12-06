package com.laundromat.notification;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationClient client;

    public NotificationController(NotificationClient client) {
        this.client = client;
    }

    // Signed-in customers only see their own notifications (userId comes from the session)
    @GetMapping
    public List<NotificationClient.Notification> mine(HttpSession session) {
        if (!(session.getAttribute("userId") instanceof Number id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in");
        }
        return client.forUser(id.longValue());
    }
}