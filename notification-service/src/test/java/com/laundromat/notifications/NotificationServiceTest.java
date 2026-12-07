package com.laundromat.notifications;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",   // no broker needed
        "spring.datasource.url=jdbc:h2:mem:notif-test;DB_CLOSE_DELAY=-1",
        "app.internal-token=test-token"})
@AutoConfigureMockMvc
class NotificationServiceTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired NotificationService service;

    private static long newUserId() { return ThreadLocalRandom.current().nextLong(1_000_000, Long.MAX_VALUE / 2); }

    private String reservationCreated(String eventId, long userId) {
        return """
            {"eventId":"%s","eventType":"ReservationCreated","version":1,"occurredAt":"2026-12-05T10:00:00Z",
             "source":"laundromat-core","unexpectedField":true,
             "data":{"reservationId":12,"userId":%d,"machineId":3,"machineNumber":"W001",
                     "startTime":"2026-12-07T10:00:00","endTime":"2026-12-07T11:00:00"}}
            """.formatted(eventId, userId);
    }

    @Test
    void reservationCreatedBecomesANotification() throws Exception {
        long user = newUserId();
        service.handle(json.readTree(reservationCreated(UUID.randomUUID().toString(), user)));

        mvc.perform(get("/internal/notifications").param("userId", String.valueOf(user)).header("X-Internal-Token", "test-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("ReservationCreated"))
                .andExpect(jsonPath("$[0].message").value(org.hamcrest.Matchers.containsString("Reservation #12")));
    }

    @Test
    void paymentCompletedBecomesANotification() throws Exception {
        long user = newUserId();
        service.handle(json.readTree("""
            {"eventId":"%s","eventType":"PaymentCompleted","version":1,"occurredAt":"2026-12-05T10:00:00Z",
             "data":{"paymentId":4,"reservationId":12,"userId":%d,"amount":5.00,"currency":"CAD"}}
            """.formatted(UUID.randomUUID(), user)));

        mvc.perform(get("/internal/notifications").param("userId", String.valueOf(user)).header("X-Internal-Token", "test-token"))
                .andExpect(jsonPath("$[0].message").value(org.hamcrest.Matchers.containsString("$5.00 CAD")));
    }

    @Test
    void duplicateDeliveryIsStoredOnce() throws Exception {
        long user = newUserId();
        String event = reservationCreated(UUID.randomUUID().toString(), user);
        service.handle(json.readTree(event));
        service.handle(json.readTree(event));

        mvc.perform(get("/internal/notifications").param("userId", String.valueOf(user)).header("X-Internal-Token", "test-token"))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unknownEventTypesAreIgnoredAndMalformedOnesRejected() throws Exception {
        service.handle(json.readTree("{\"eventId\":\"x1\",\"eventType\":\"MachineStarted\",\"data\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> service.handle(json.readTree("{\"data\":{}}")));
    }

    @Test
    void internalEndpointRequiresToken() throws Exception {
        mvc.perform(get("/internal/notifications").param("userId", "1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/notifications").param("userId", "1").header("X-Internal-Token", "wrong"))
                .andExpect(status().isUnauthorized());
    }
}

