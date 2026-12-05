package com.laundromat.event;

import java.time.Instant;
import java.util.UUID;

/** Wire format of every message on the broker. Bump "version" on breaking changes. */
public record EventEnvelope(String eventId, String eventType, int version, Instant occurredAt, String source, Object data) {

    public static EventEnvelope of(String eventType, Object data) {
        return new EventEnvelope(UUID.randomUUID().toString(), eventType, 1,
                Instant.now(), "laundromat-core", data);
    }
}
