package com.laundromat.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import com.laundromat.testsupport.RecordingEventPublisher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static com.laundromat.testsupport.ApiTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RecordingEventPublisher.Config.class)
class ReservationEventTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MachineRepository machines;
    @Autowired RecordingEventPublisher recorder;

    private long countFor(String machineNumber) {
        return recorder.ofType("ReservationCreated").stream()
                .filter(s -> machineNumber.equals(json.valueToTree(s.envelope()).at("/data/machineNumber").asText()))
                .count();
    }

    @Test
    void createdReservationIsPublishedWithContractShape() throws Exception {
        MockHttpSession customer = registerAndLogin(mvc);
        Machine machine = machines.save(new Machine("EVT-" + unique(), "WASHER"));
        LocalDateTime start = LocalDateTime.now().plusDays(3).truncatedTo(ChronoUnit.MINUTES);

        String body = mvc.perform(post("/api/reservations").session(customer).contentType(APPLICATION_JSON)
                        .content(reservationBody(machine.getId(), start, 60)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("reservationId").asLong();

        var sent = recorder.ofType("ReservationCreated").stream()
                .filter(s -> json.valueToTree(s.envelope()).at("/data/reservationId").asLong() == id).toList();
        assertEquals(1, sent.size());
        assertEquals("reservation.created", sent.get(0).routingKey());

        JsonNode n = json.valueToTree(sent.get(0).envelope());
        assertEquals(1, n.get("version").asInt());
        assertEquals("laundromat-core", n.get("source").asText());
        assertEquals(machine.getMachineNumber(), n.at("/data/machineNumber").asText());
        assertTrue(n.has("eventId") && n.has("occurredAt"));
    }

    @Test
    void rejectedReservationPublishesNothing() throws Exception {
        Machine machine = machines.save(new Machine("EVT-" + unique(), "WASHER"));
        LocalDateTime start = LocalDateTime.now().plusDays(4).truncatedTo(ChronoUnit.MINUTES);

        mvc.perform(post("/api/reservations").session(registerAndLogin(mvc)).contentType(APPLICATION_JSON)
                .content(reservationBody(machine.getId(), start, 60))).andExpect(status().isCreated());
        mvc.perform(post("/api/reservations").session(registerAndLogin(mvc)).contentType(APPLICATION_JSON)
                .content(reservationBody(machine.getId(), start.plusMinutes(10), 60))).andExpect(status().isConflict());

        assertEquals(1, countFor(machine.getMachineNumber()));
    }
}