package com.laundromat.availability;

import com.laundromat.model.Machine;
import com.laundromat.model.Reservation;
import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a day's opening hours into fixed start times and marks which ones a machine can be
 * booked at for the requested duration. The reservation endpoint still re-checks overlap with
 * a lock, so two people picking the same slot at once can't both get it.
 */
@Service
public class TimeSlotService {

    private final MachineRepository machines;
    private final ReservationRepository reservations;
    private final LocalTime openTime;
    private final LocalTime closeTime;
    private final int slotMinutes;
    private final int maxDaysAhead;

    public TimeSlotService(MachineRepository machines,
                           ReservationRepository reservations,
                           @Value("${app.booking.open-time:00:00}") LocalTime openTime,
                           @Value("${app.booking.close-time:00:00}") LocalTime closeTime,
                           @Value("${app.booking.slot-minutes:30}") int slotMinutes,
                           @Value("${app.booking.max-days-ahead:14}") int maxDaysAhead) {
        this.machines = machines;
        this.reservations = reservations;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.slotMinutes = slotMinutes;
        this.maxDaysAhead = maxDaysAhead;
    }

    public TimeSlots slots(Long machineId, LocalDate date, int durationMinutes) {
        if (durationMinutes < 15 || durationMinutes > 240 || durationMinutes % 15 != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "duration must be 15 to 240 minutes, in steps of 15");
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        if (date.isBefore(today) || date.isAfter(today.plusDays(maxDaysAhead))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "date must be between today and " + maxDaysAhead + " days ahead");
        }

        Machine machine = machines.findById(machineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine not found"));
        // Same rule the reservation endpoint applies
        boolean bookable = machine.isActive()
                && !"OUT_OF_SERVICE".equalsIgnoreCase(machine.getStatus())
                && !"IN_USE".equalsIgnoreCase(machine.getStatus());

        // open == close means open 24 hours: start times run through the whole day, and a
        // late booking may run past midnight. Otherwise every booking must end by closing time.
        boolean allDay = openTime.equals(closeTime);
        LocalDateTime dayOpen = date.atTime(openTime);
        LocalDateTime lastEnd = allDay
                ? date.plusDays(1).atTime(openTime).plusMinutes(durationMinutes)
                : date.atTime(closeTime);
        List<Reservation> blocking = reservations.findBlockingReservations(machineId, dayOpen, lastEnd);

        List<TimeSlots.Slot> slots = new ArrayList<>();
        for (LocalDateTime start = dayOpen;
             allDay ? start.toLocalDate().equals(date) : !start.plusMinutes(durationMinutes).isAfter(lastEnd);
             start = start.plusMinutes(slotMinutes)) {
            LocalDateTime end = start.plusMinutes(durationMinutes);
            boolean available = bookable && start.isAfter(now) && !overlaps(blocking, start, end);
            slots.add(new TimeSlots.Slot(start, end, available));
        }
        return new TimeSlots(machineId, date, durationMinutes, bookable, slots);
    }

    private static boolean overlaps(List<Reservation> blocking, LocalDateTime start, LocalDateTime end) {
        for (Reservation r : blocking) {
            if (r.getStartTime().isBefore(end) && r.getEndTime().isAfter(start)) {
                return true;
            }
        }
        return false;
    }
}
