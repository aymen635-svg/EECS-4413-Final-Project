package com.laundromat.availability;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Bookable start times for one machine on one day, for a given duration. */
public record TimeSlots(
        Long machineId,
        LocalDate date,
        int durationMinutes,
        boolean bookable,
        List<Slot> slots
) {
    /** available is false when the slot is in the past or overlaps an existing reservation. */
    public record Slot(LocalDateTime start, LocalDateTime end, boolean available) {
    }
}
