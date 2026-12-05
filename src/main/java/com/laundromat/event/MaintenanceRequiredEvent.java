package com.laundromat.event;

public record MaintenanceRequiredEvent(Long maintenanceId, Long machineId, String machineNumber,
                                       String type, String reason) implements DomainEvent {
    public String eventType() { return "MaintenanceRequired"; }
    public String routingKey() { return "maintenance.required"; }
}