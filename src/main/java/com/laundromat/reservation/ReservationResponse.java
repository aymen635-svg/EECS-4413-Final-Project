package com.laundromat.reservation;

import com.laundromat.model.Reservation;

import java.time.LocalDateTime;

public record ReservationResponse(

        Long reservationId,
        Long userId,
        Long machineId,
        String machineNumber,
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime createdAt,
        String status

) {

    public ReservationResponse(Reservation r) {

        this(
                r.getId(),
                r.getUser().getId(),
                r.getMachine().getId(),
                r.getMachine().getMachineNumber(),
                r.getStartTime(),
                r.getEndTime(),
                r.getCreatedAt(),
                r.getStatus()
        );
    }
}