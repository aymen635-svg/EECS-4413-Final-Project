package com.laundromat.reservation;

import com.laundromat.model.Machine;
import com.laundromat.model.Reservation;
import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.ReservationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static com.laundromat.testsupport.ApiTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Many customers booking at the same instant. Statuses come back from the real REST API. */
@SpringBootTest(properties = "app.simulation.enabled=false")
@AutoConfigureMockMvc
class ReservationConcurrencyTest {

    private static final List<String> BLOCKING = List.of("PENDING_PAYMENT", "CONFIRMED");

    @Autowired MockMvc mvc;
    @Autowired MachineRepository machines;
    @Autowired ReservationRepository reservations;

    /** Starts every job at the same moment and returns their HTTP statuses. */
    private List<Integer> fireTogether(List<Callable<Integer>> jobs) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(jobs.size());
        try {
            CountDownLatch ready = new CountDownLatch(jobs.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> job : jobs) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return job.call();
                }));
            }
            assertTrue(ready.await(15, TimeUnit.SECONDS), "workers did not start");
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> f : futures) statuses.add(f.get(90, TimeUnit.SECONDS));
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<Integer> book(MockHttpSession who, Long machineId, LocalDateTime start, int minutes) {
        return () -> mvc.perform(post("/api/reservations").session(who).contentType(APPLICATION_JSON)
                        .content(reservationBody(machineId, start, minutes)))
                .andReturn().getResponse().getStatus();
    }

    private Machine freshMachine() { return machines.save(new Machine("CC-" + unique(), "WASHER")); }

    private static LocalDateTime slot(int daysAhead) {
        return LocalDateTime.now().plusDays(daysAhead).truncatedTo(ChronoUnit.HOURS);
    }

    private long countOf(List<Integer> statuses, int status) {
        return statuses.stream().filter(s -> s == status).count();
    }

    private List<Reservation> blocking(Long machineId) {
        return reservations.findByMachineId(machineId).stream().filter(r -> BLOCKING.contains(r.getStatus())).toList();
    }

    @Test
    void sameMachineSameSlot_exactlyOneCustomerWins() throws Exception {
        Machine machine = freshMachine();
        LocalDateTime start = slot(10);
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < 15; i++) jobs.add(book(registerAndLogin(mvc), machine.getId(), start, 60));

        List<Integer> statuses = fireTogether(jobs);

        assertEquals(1, countOf(statuses, 201), "exactly one booking may succeed: " + statuses);
        assertEquals(14, countOf(statuses, 409), "all others must be conflicts: " + statuses);
        assertEquals(1, blocking(machine.getId()).size());
    }

    @Test
    void overlappingWindows_neverProduceTwoOverlappingBookings() throws Exception {
        Machine machine = freshMachine();
        LocalDateTime base = slot(11);
        List<Callable<Integer>> jobs = new ArrayList<>();
        // 12 customers, 60-minute bookings starting every 20 minutes: heavy overlap
        for (int i = 0; i < 12; i++) jobs.add(book(registerAndLogin(mvc), machine.getId(), base.plusMinutes(20L * i), 60));

        List<Integer> statuses = fireTogether(jobs);

        List<Reservation> won = blocking(machine.getId());
        assertEquals(countOf(statuses, 201), won.size());
        assertTrue(won.size() >= 1);
        for (int a = 0; a < won.size(); a++) {
            for (int b = a + 1; b < won.size(); b++) {
                Reservation x = won.get(a), y = won.get(b);
                boolean overlap = x.getStartTime().isBefore(y.getEndTime()) && y.getStartTime().isBefore(x.getEndTime());
                assertFalse(overlap, "overlap between reservations " + x.getId() + " and " + y.getId());
            }
        }
    }

    @Test
    void disjointSlotsOnOneMachine_allSucceed() throws Exception {
        Machine machine = freshMachine();
        LocalDateTime base = slot(12);
        List<Callable<Integer>> jobs = new ArrayList<>();
        for (int i = 0; i < 10; i++) jobs.add(book(registerAndLogin(mvc), machine.getId(), base.plusHours(i), 60));

        List<Integer> statuses = fireTogether(jobs);

        assertEquals(10, countOf(statuses, 201), "locking must not reject non-conflicting bookings: " + statuses);
    }

    @Test
    void differentMachinesAreIndependent_oneWinnerEach() throws Exception {
        List<Machine> fleet = new ArrayList<>();
        List<Callable<Integer>> jobs = new ArrayList<>();
        LocalDateTime start = slot(13);
        for (int m = 0; m < 5; m++) {
            Machine machine = freshMachine();
            fleet.add(machine);
            for (int c = 0; c < 3; c++) jobs.add(book(registerAndLogin(mvc), machine.getId(), start, 60));
        }

        List<Integer> statuses = fireTogether(jobs);

        assertEquals(5, countOf(statuses, 201));
        assertEquals(10, countOf(statuses, 409));
        for (Machine machine : fleet) assertEquals(1, blocking(machine.getId()).size());
    }
}
