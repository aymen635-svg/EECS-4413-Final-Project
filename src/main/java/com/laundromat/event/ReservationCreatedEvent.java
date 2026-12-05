package com.laundromat.event;

import java.time.LocalDateTime;

public record ReservationCreatedEvent(Long reservationId, Long userId, Long machineId, String machineNumber, LocalDateTime startTime,LocalDateTime endTime) implements DomainEvent {
    public String eventType() { 
        return "ReservationCreated"; 
    }
    public String routingKey() { 
        return "reservation.created"; 
    }
}