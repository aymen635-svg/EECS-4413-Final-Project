package com.laundromat.simulation;

import com.laundromat.event.MachineCycleCompletedEvent;
import com.laundromat.event.MachineFailureEvent;
import com.laundromat.event.MachineStartedEvent;
import com.laundromat.machine.MachineStatus;
import com.laundromat.maintenance.MaintenanceService;
import com.laundromat.model.Machine;
import com.laundromat.model.Reservation;
import com.laundromat.repository.MachineRepository;
import com.laundromat.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Service
public class MachineSimulationService {

    private static final Logger log = LoggerFactory.getLogger(MachineSimulationService.class);

    private final MachineRepository machines;
    private final SimulationReservationRepository reservations;
    private final MaintenanceService maintenance;
    private final PaymentService payments;
    private final ApplicationEventPublisher events;
    private final double failureRate;
    private final long leadMinutes;
    private final int cyclesBetweenMaintenance;
    private final Random random = new Random();

    public MachineSimulationService(MachineRepository machines, SimulationReservationRepository reservations,
                                    MaintenanceService maintenance, PaymentService payments,
                                    ApplicationEventPublisher events,
                                    @Value("${app.simulation.failure-rate:0.02}") double failureRate,
                                    @Value("${app.simulation.reserved-lead-minutes:5}") long leadMinutes,
                                    @Value("${app.simulation.cycles-between-maintenance:25}") int cyclesBetweenMaintenance) {
        this.machines = machines;
        this.reservations = reservations;
        this.maintenance = maintenance;
        this.payments = payments;
        this.events = events;
        this.failureRate = failureRate;
        this.leadMinutes = leadMinutes;
        this.cyclesBetweenMaintenance = cyclesBetweenMaintenance;
    }

    /**
     * Advances one machine. {@code now} is a parameter so tests can move through time without sleeping.
     * The machine row is locked, so this is safe against concurrent bookings and other app instances.
     */
    @Transactional
    public void tickMachine(Long machineId, LocalDateTime now) {
        Machine machine = machines.findByIdForUpdate(machineId).orElse(null);
        if (machine == null || !machine.isActive()) return;

        switch (machine.getStatus()) {
            case MachineStatus.IN_USE -> finishCycleIfDone(machine, now);
            case MachineStatus.CYCLE_COMPLETE -> machine.setStatus(MachineStatus.AVAILABLE);
            case MachineStatus.AVAILABLE, MachineStatus.RESERVED -> startOrReserve(machine, now);
            default -> { }   // OUT_OF_SERVICE (maintenance owns it) or an unknown status: leave alone
        }
    }

    private void startOrReserve(Machine machine, LocalDateTime now) {
        // Paid bookings whose window passed without the machine running (e.g. app was down)
        for (Reservation missed : reservations.findFinished(machine.getId(), now)) {
            missed.setStatus("COMPLETED");
            log.info("Reservation {} on {} ended without a cycle; marked COMPLETED", missed.getId(), machine.getMachineNumber());
        }

        List<Reservation> running = reservations.findRunning(machine.getId(), now);
        if (!running.isEmpty()) {
            Reservation reservation = running.get(0);
            machine.setStatus(MachineStatus.IN_USE);
            events.publishEvent(new MachineStartedEvent(machine.getId(), machine.getMachineNumber(), reservation.getId(), now));
            log.info("Machine {} started for reservation {}", machine.getMachineNumber(), reservation.getId());
            if (failureRate > 0 && random.nextDouble() < failureRate) {
                fail(machine, reservation, "Simulated motor fault", now);
            }
            return;
        }

        boolean startingSoon = !reservations.findStartingBetween(machine.getId(), now, now.plusMinutes(leadMinutes)).isEmpty();
        if (startingSoon) {
            machine.setStatus(MachineStatus.RESERVED);
        } else if (MachineStatus.RESERVED.equals(machine.getStatus())) {
            machine.setStatus(MachineStatus.AVAILABLE);   // the booking was cancelled
        }
    }

    private void finishCycleIfDone(Machine machine, LocalDateTime now) {
        List<Reservation> finished = reservations.findFinished(machine.getId(), now);
        if (finished.isEmpty()) return;

        for (Reservation reservation : finished) {
            reservation.setStatus("COMPLETED");
            events.publishEvent(new MachineCycleCompletedEvent(machine.getId(), machine.getMachineNumber(), reservation.getId(), now));
            log.info("Machine {} completed cycle for reservation {}", machine.getMachineNumber(), reservation.getId());
        }
        machine.setStatus(MachineStatus.CYCLE_COMPLETE);

        if (!maintenance.hasOpen(machine.getId())
                && maintenance.wearThresholdReached(machine.getId(), cyclesBetweenMaintenance)) {
            maintenance.openFor(machine, "WEAR",
                    "Preventive maintenance after " + cyclesBetweenMaintenance + " completed cycles");
        }
    }

    /** Admin/demo trigger: breaks a machine immediately. */
    @Transactional
    public void forceFailure(Long machineId, String reason) {
        Machine machine = machines.findByIdForUpdate(machineId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Machine not found"));
        if (MachineStatus.OUT_OF_SERVICE.equals(machine.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Machine is already out of service");
        }
        LocalDateTime now = LocalDateTime.now();
        Reservation running = reservations.findRunning(machineId, now).stream().findFirst().orElse(null);
        fail(machine, running, reason, now);
    }

    private void fail(Machine machine, Reservation running, String reason, LocalDateTime now) {
        if (running != null) {
            running.setStatus("CANCELLED");
            payments.refundReservation(running.getId());
        }
        events.publishEvent(new MachineFailureEvent(machine.getId(), machine.getMachineNumber(), reason, now));
        if (maintenance.hasOpen(machine.getId())) {
            machine.setStatus(MachineStatus.OUT_OF_SERVICE);
        } else {
            maintenance.openFor(machine, "FAILURE", reason);   // sets OUT_OF_SERVICE, emits MaintenanceRequired
        }
        log.warn("Machine {} failed: {}", machine.getMachineNumber(), reason);
    }
}