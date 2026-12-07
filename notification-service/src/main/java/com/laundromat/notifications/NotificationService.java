
package com.laundromat.notifications;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEE MMM d, h:mm a", Locale.CANADA);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void handle(JsonNode event) {
        String eventId = event.path("eventId").asText("");
        String type = event.path("eventType").asText("");
        JsonNode data = event.path("data");

        if (eventId.isBlank() || type.isBlank()) {
            throw new IllegalArgumentException("Malformed event envelope");
        }

        Notification notification = switch (type) {
            case "ReservationCreated" -> build(eventId, type, data,
                    String.format(Locale.ROOT,
                            "Reservation #%d for machine %s is held from %s to %s. Complete payment to confirm it.",
                            data.path("reservationId").asLong(),
                            data.path("machineNumber").asText("?"),
                            when(data.path("startTime")),
                            when(data.path("endTime"))));

            case "PaymentCompleted" -> build(eventId, type, data,
                    String.format(Locale.ROOT,
                            "Payment of $%.2f %s received for reservation #%d. Your booking is confirmed.",
                            data.path("amount").decimalValue(),
                            data.path("currency").asText("CAD"),
                            data.path("reservationId").asLong()));

            default -> null;
        };

        if (notification == null) {
            log.debug("Ignoring event type {}", type);
            return;
        }

        if (repository.existsByEventId(eventId)) {
            log.info("Duplicate event {} ignored", eventId);
            return;
        }

        repository.save(notification);

        log.info("[SIMULATED NOTIFICATION] user={} {}",
                notification.getUserId(), notification.getMessage());
    }

    private Notification build(String eventId, String type,
                               JsonNode data, String message) {
        if (!data.hasNonNull("userId")) {
            throw new IllegalArgumentException(type + " event has no userId");
        }

        return new Notification(
                eventId,
                data.get("userId").asLong(),
                type,
                message
        );
    }

    private static String when(JsonNode node) {
        try {
            return LocalDateTime.parse(node.asText()).format(WHEN);
        } catch (DateTimeParseException e) {
            return node.asText("?");
        }
    }
}

