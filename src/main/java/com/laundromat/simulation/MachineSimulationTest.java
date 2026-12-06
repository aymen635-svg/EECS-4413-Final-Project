package com.laundromat.simulation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.maintenance.MaintenanceRepository;
import com.laundromat.model.Machine;
import com.laundromat.model.Reservation;
import com.laundromat.model.User;
import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.ReservationRepository;
import com.laundromat.repository.UserRepository;
import com.laundromat.testsupport.RecordingEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static com.laundromat.testsupport.ApiTestSupport.unique;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "app.simulation.enabled=false",              // tests drive the clock themselves
        "app.simulation.failure-rate=0",
        "app.simulation.cycles-between-maintenance=3"})
@Import(RecordingEventPublisher.Config.class)
class MachineSimulationTest {

    @Autowired MachineSimulationService simulation;
    @Autowired MachineRepository machines;
    @Autowired UserRepository users;
    @Autowired ReservationRepository reservations;
    @Autowired MaintenanceRepository maintenance;
    @Autowired RecordingEventPublisher recorder;
    @Autowired ObjectMapper json;

    private User user() { return users.save(new User("Sim", "sim-" + unique() + "@test.com", "x", "CUSTOMER")); }

    private Machine machine() { return machines.save(new Machine("SIM-" + unique(), "WASHER")); }

    private Reservation confirmed(User user, Machine machine, LocalDateTime start, int minutes) {
        Reservation r = new Reservation(user, machine, start, start.plusMinutes(minutes));
        r.setStatus("CONFIRMED");
        return reservations.save(r);
    }

    private String status(Machine m) { return machines.findById(m.getId()).orElseThrow().getStatus(); }

    private List<String> eventTypes(Machine m) {
        return recorder.all().stream()
                .filter(s -> m.getMachineNumber().equals(json.valueToTree(s.envelope()).at("/data/machineNumber").asText()))
                .map(s -> s.envelope().eventType()).toList();
    }

    @Test
    void machineMovesThroughReservedInUseCycleCompleteAndBackToAvailable() {
        Machine m = machine();
        LocalDateTime start = LocalDateTime.now().plusHours(1).truncatedTo(ChronoUnit.MINUTES);
        Reservation r = confirmed(user(), m, start, 45);

        simulation.tickMachine(m.getId(), start.minusMinutes(2));
        assertEquals("RESERVED", status(m));
        simulation.tickMachine(m.getId(), start.plusMinutes(1));
        assertEquals("IN_USE", status(m));
        simulation.tickMachine(m.getId(), start.plusMinutes(46));
        assertEquals("CYCLE_COMPLETE", status(m));
        assertEquals("COMPLETED", reservations.findById(r.getId()).orElseThrow().getStatus());
        simulation.tickMachine(m.getId(), start.plusMinutes(47));
        assertEquals("AVAILABLE", status(m));

        assertEquals(List.of("MachineStarted", "MachineCycleCompleted"), eventTypes(m));
    }

    @Test
    void forcedFailureOpensMaintenanceCancelsRunningReservationAndEmitsEventsInOrder() {
        Machine m = machine();
        LocalDateTime now = LocalDateTime.now();
        Reservation r = confirmed(user(), m, now.minusMinutes(5), 30);

        simulation.tickMachine(m.getId(), now);
        assertEquals("IN_USE", status(m));

        simulation.forceFailure(m.getId(), "Drum motor stalled");

        assertEquals("OUT_OF_SERVICE", status(m));
        assertEquals("CANCELLED", reservations.findById(r.getId()).orElseThrow().getStatus());
        assertTrue(maintenance.existsByMachineIdAndStatus(m.getId(), "OPEN"));
        assertEquals(List.of("MachineStarted", "MachineFailure", "MaintenanceRequired"), eventTypes(m));
    }

    @Test
    void outOfServiceMachineIsLeftAlone() {
        Machine m = machine();
        m.setStatus("OUT_OF_SERVICE");
        machines.save(m);
        LocalDateTime now = LocalDateTime.now();
        confirmed(user(), m, now.minusMinutes(5), 30);

        simulation.tickMachine(m.getId(), now);

        assertEquals("OUT_OF_SERVICE", status(m));
        assertTrue(eventTypes(m).isEmpty());
    }

    @Test
    void machineNeedsMaintenanceAfterConfiguredNumberOfCycles() {
        Machine m = machine();
        User u = user();
        LocalDateTime base = LocalDateTime.now().minusHours(6);

        for (int i = 0; i < 3; i++) {
            LocalDateTime start = base.plusHours(i);
            confirmed(u, m, start, 30);
            simulation.tickMachine(m.getId(), start.plusMinutes(1));    // IN_USE
            simulation.tickMachine(m.getId(), start.plusMinutes(31));   // cycle done
            if (i < 2) {
                assertEquals("CYCLE_COMPLETE", status(m));
                simulation.tickMachine(m.getId(), start.plusMinutes(32));   // back to AVAILABLE
            }
        }

        assertEquals("OUT_OF_SERVICE", status(m));
        assertTrue(maintenance.existsByMachineIdAndStatus(m.getId(), "OPEN"));
        List<String> types = eventTypes(m);
        assertEquals("MaintenanceRequired", types.get(types.size() - 1));
    }
}