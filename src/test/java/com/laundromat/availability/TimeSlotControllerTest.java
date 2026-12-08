package com.laundromat.availability;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import com.laundromat.testsupport.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/machines/{id}/slots: the reserve page's date-then-time picker. */
@SpringBootTest
@AutoConfigureMockMvc
class TimeSlotControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MachineRepository machineRepository;

    private static final LocalDate TOMORROW = LocalDate.now().plusDays(1);

    private Machine newMachine() {
        return machineRepository.save(new Machine("SLOT-" + ApiTestSupport.unique(), "WASHER"));
    }

    private JsonNode slots(Long machineId, LocalDate date, int duration) throws Exception {
        String body = mvc.perform(get("/api/machines/" + machineId + "/slots")
                        .param("date", date.toString())
                        .param("duration", String.valueOf(duration)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    /** start time "HH:mm" -> available */
    private static Map<String, Boolean> byStart(JsonNode result) {
        Map<String, Boolean> map = new HashMap<>();
        for (JsonNode s : result.get("slots")) {
            map.put(s.get("start").asText().substring(11, 16), s.get("available").asBoolean());
        }
        return map;
    }

    private Long reserve(MockHttpSession session, Long machineId, LocalDateTime start, int minutes) throws Exception {
        String body = mvc.perform(post("/api/reservations").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ApiTestSupport.reservationBody(machineId, start, minutes)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("reservationId").asLong();
    }

    @Test
    void freeMachineHasEverySlotOfTheDayAvailable() throws Exception {
        JsonNode result = slots(newMachine().getId(), TOMORROW, 60);

        assertTrue(result.get("bookable").asBoolean());
        // Open 24 hours: every 30 minutes from 00:00 to 23:30; the last one runs past midnight
        assertEquals(48, result.get("slots").size());
        assertEquals(TOMORROW + "T00:00:00", result.get("slots").get(0).get("start").asText());
        assertEquals(TOMORROW + "T23:30:00", result.get("slots").get(47).get("start").asText());
        assertEquals(TOMORROW.plusDays(1) + "T00:30:00", result.get("slots").get(47).get("end").asText());
        for (JsonNode s : result.get("slots")) {
            assertTrue(s.get("available").asBoolean());
        }
    }

    @Test
    void bookingAfterMidnightBlocksLateSlotsOfThePreviousDay() throws Exception {
        Machine machine = newMachine();
        LocalDate dayAfter = TOMORROW.plusDays(1);
        reserve(ApiTestSupport.registerAndLogin(mvc), machine.getId(), dayAfter.atStartOfDay(), 60);

        Map<String, Boolean> slots = byStart(slots(machine.getId(), TOMORROW, 60));

        assertTrue(slots.get("23:00"));    // ends exactly at midnight
        assertFalse(slots.get("23:30"));   // would run into 00:00-01:00 the next day
    }

    @Test
    void reservedTimeBlocksEveryOverlappingStart() throws Exception {
        Machine machine = newMachine();
        reserve(ApiTestSupport.registerAndLogin(mvc), machine.getId(), TOMORROW.atTime(10, 0), 60);

        Map<String, Boolean> slots = byStart(slots(machine.getId(), TOMORROW, 60));

        assertTrue(slots.get("09:00"));    // ends exactly when the booking starts
        assertFalse(slots.get("09:30"));   // would run into 10:00-11:00
        assertFalse(slots.get("10:00"));
        assertFalse(slots.get("10:30"));
        assertTrue(slots.get("11:00"));    // starts exactly when the booking ends
    }

    @Test
    void cancelledReservationFreesItsSlots() throws Exception {
        Machine machine = newMachine();
        MockHttpSession customer = ApiTestSupport.registerAndLogin(mvc);
        Long id = reserve(customer, machine.getId(), TOMORROW.atTime(14, 0), 60);
        assertFalse(byStart(slots(machine.getId(), TOMORROW, 60)).get("14:00"));

        mvc.perform(patch("/api/reservations/" + id + "/cancel").session(customer))
                .andExpect(status().isOk());

        assertTrue(byStart(slots(machine.getId(), TOMORROW, 60)).get("14:00"));
    }

    @Test
    void slotsAlreadyPastAreNotAvailableToday() throws Exception {
        JsonNode result = slots(newMachine().getId(), LocalDate.now(), 30);
        LocalDateTime now = LocalDateTime.now();
        for (JsonNode s : result.get("slots")) {
            if (!LocalDateTime.parse(s.get("start").asText()).isAfter(now)) {
                assertFalse(s.get("available").asBoolean(), "past slot offered: " + s);
            }
        }
    }

    @Test
    void outOfServiceMachineHasNoAvailableSlots() throws Exception {
        Machine machine = newMachine();
        machine.setStatus("OUT_OF_SERVICE");
        machineRepository.save(machine);

        JsonNode result = slots(machine.getId(), TOMORROW, 60);

        assertFalse(result.get("bookable").asBoolean());
        for (JsonNode s : result.get("slots")) {
            assertFalse(s.get("available").asBoolean());
        }
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        Long id = newMachine().getId();
        String url = "/api/machines/" + id + "/slots";

        mvc.perform(get(url).param("date", TOMORROW.toString()).param("duration", "50"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).param("date", TOMORROW.toString()).param("duration", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).param("date", LocalDate.now().minusDays(1).toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).param("date", LocalDate.now().plusDays(15).toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(get(url).param("date", "not-a-date"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/machines/999999/slots").param("date", TOMORROW.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Machine not found"));
    }
}
