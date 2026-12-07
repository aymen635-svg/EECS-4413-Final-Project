package com.laundromat.event;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class EventBridgeTest {

    @Test
    void paymentCompletedIsMappedToContract() {
        EventPublisher publisher = mock(EventPublisher.class);
        new EventBridge(publisher, "CAD")
                .onPaymentCompleted(new PaymentCompletedEvent(1L, 2L, 3L, new BigDecimal("5.00")));

        ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(publisher).publish(eq("payment.completed"), captor.capture());
        EventEnvelope envelope = captor.getValue();
        assertEquals("PaymentCompleted", envelope.eventType());
        Map<?, ?> data = (Map<?, ?>) envelope.data();
        assertEquals(2L, data.get("reservationId"));
        assertEquals("CAD", data.get("currency"));
    }

    @Test
    void brokerFailureNeverReachesTheCaller() {
        EventPublisher publisher = mock(EventPublisher.class);
        doThrow(new RuntimeException("broker down")).when(publisher).publish(any(), any());
        assertDoesNotThrow(() -> new EventBridge(publisher, "CAD").onDomainEvent(
                new MachineFailureEvent(1L, "W001", "test", null)));
    }
}