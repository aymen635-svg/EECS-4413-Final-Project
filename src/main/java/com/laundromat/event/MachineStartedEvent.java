package com.laundromat.event;

import java.time.LocalDateTime;

public record MachineStartedEvent(Long machineId, String machineNumber, Long reservationId, LocalDateTime startedAt) implements DomainEvent {
    public String eventType() { 
        return "MachineStarted"; 
    }
    public String routingKey() { 
        return "machine.started"; 
    }
}
