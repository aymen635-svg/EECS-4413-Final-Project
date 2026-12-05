package com.laundromat.maintenance;


import java.time.LocalDateTime;

public record MaintenanceResponse(Long maintenanceId, Long machineId, String machineNumber, String type,
                                  String status, String description, LocalDateTime openedAt,
                                  LocalDateTime completedAt) {

    public static MaintenanceResponse from(MaintenanceRecord r) {
        return new MaintenanceResponse(r.getId(), r.getMachine().getId(), r.getMachine().getMachineNumber(),
                r.getType(), r.getStatus(), r.getDescription(), r.getOpenedAt(), r.getCompletedAt());
    }
}