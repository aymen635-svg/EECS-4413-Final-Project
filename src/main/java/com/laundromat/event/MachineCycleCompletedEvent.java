package com.laundromat.event;

import java.time.LocalDateTime;

public record MachineCycleCompletedEvent(Long machineId, String machineNumber, Long reservationId, LocalDateTime completedAt) implements DomainEvent {
    public String eventType() { 
        return "MachineCycleCompleted"; 
    }
    public String routingKey() { 
        return "machine.cycle-completed"; 
    }
}