package com.laundromat.event;

import java.time.LocalDateTime;

public record MachineFailureEvent(Long machineId, String machineNumber, String reason,LocalDateTime occurredAt) implements DomainEvent {
    public String eventType() { return "MachineFailure"; }
    public String routingKey() { return "machine.failure"; }
}
