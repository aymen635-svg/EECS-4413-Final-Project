package com.laundromat.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.laundromat.model.Machine;
import com.laundromat.repository.MachineRepository;
import com.laundromat.repository.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The customer journey the UI drives: reserve (reserve.html) -> checkout (payments.html)
 * -> my reservations (cancel). Uses the real booking and payment APIs together.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReserveCheckoutFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MachineRepository machineRepository;
    @Autowired PaymentRepository paymentRepository;

    private MockHttpSession newCustomer() throws Exception {
        String email = "flow-" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Flow\",\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
        return (MockHttpSession) mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private String reservationBody(Long machineId, LocalDateTime start, int minutes) {
        return "{\"machineId\":" + machineId + ",\"startTime\":\"" + start +
                "\",\"endTime\":\"" + start.plusMinutes(minutes) + "\"}";
    }

    @Test
    void reserveThenPayThenCancelRefunds() throws Exception {
        MockHttpSession customer = newCustomer();
        Machine machine = machineRepository.save(
                new Machine("FLOW-" + UUID.randomUUID().toString().substring(0, 8), "WASHER"));
        LocalDateTime start = LocalDateTime.now().plusDays(2).truncatedTo(ChronoUnit.MINUTES);

        // reserve.html: create the reservation
        String created = mvc.perform(post("/api/reservations").session(customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(machine.getId(), start, 60)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andReturn().getResponse().getContentAsString();
        long reservationId = json.readTree(created).get("reservationId").asLong();

        // The slot is held: an overlapping booking is rejected
        mvc.perform(post("/api/reservations").session(newCustomer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(machine.getId(), start.plusMinutes(30), 60)))
                .andExpect(status().isConflict());

        // payments.html: quote, a declined attempt, then a successful one
        mvc.perform(get("/api/payments/quote").param("reservationId", String.valueOf(reservationId)).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(5.00));

        mvc.perform(post("/api/payments").session(customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationId\":" + reservationId + ",\"paymentToken\":\"tok_chargeDeclined\"}"))
                .andExpect(status().isPaymentRequired());

        mvc.perform(post("/api/payments").session(customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reservationId\":" + reservationId + ",\"paymentToken\":\"tok_visa\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/reservations/" + reservationId).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // my-reservations.html: cancelling a paid reservation refunds it
        mvc.perform(patch("/api/reservations/" + reservationId + "/cancel").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals("REFUNDED", paymentRepository
                .findByReservationIdAndPaymentStatus(reservationId, "REFUNDED").orElseThrow().getPaymentStatus());
        assertEquals(0, paymentRepository.findByReservationIdAndPaymentStatus(reservationId, "SUCCEEDED")
                .stream().count());
    }

    @Test
    void cancellingUnpaidReservationDoesNotTouchPayments() throws Exception {
        MockHttpSession customer = newCustomer();
        Machine machine = machineRepository.save(
                new Machine("FLOW-" + UUID.randomUUID().toString().substring(0, 8), "DRYER"));
        String created = mvc.perform(post("/api/reservations").session(customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(machine.getId(), LocalDateTime.now().plusDays(2).truncatedTo(ChronoUnit.MINUTES), 30)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long reservationId = json.readTree(created).get("reservationId").asLong();

        mvc.perform(patch("/api/reservations/" + reservationId + "/cancel").session(customer))
                .andExpect(status().isOk());
        assertEquals(0, paymentRepository.findByReservationId(reservationId).size());
    }

    @Test
    void invalidReservationReturnsReadableMessage() throws Exception {
        MockHttpSession customer = newCustomer();
        mvc.perform(post("/api/reservations").session(customer).contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(1L, LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.MINUTES), 30)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("startTime")));
    }
}
