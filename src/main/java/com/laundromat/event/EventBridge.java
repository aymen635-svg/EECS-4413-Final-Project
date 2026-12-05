package com.laundromat.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bridges in-process events to the broker AFTER the business transaction commits.
 * A broker failure is logged and never fails or rolls back the customer's request.
 */
@Component
public class EventBridge {

    private static final Logger log = LoggerFactory.getLogger(EventBridge.class);

    private final EventPublisher publisher;
    private final String currency;

    public EventBridge(EventPublisher publisher, @Value("${app.payment.currency:CAD}") String currency) {
        this.publisher = publisher;
        this.currency = currency;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onDomainEvent(DomainEvent event) {
        send(event.routingKey(), event.eventType(), event);
    }

    // PaymentCompletedEvent already exists (payment module), so it is mapped here
    @TransactionalEventListener(fallbackExecution = true)
    public void onPaymentCompleted(PaymentCompletedEvent e) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentId", e.paymentId());
        data.put("reservationId", e.reservationId());
        data.put("userId", e.userId());
        data.put("amount", e.amount());
        data.put("currency", currency);
        send("payment.completed", "PaymentCompleted", data);
    }

    private void send(String routingKey, String eventType, Object data) {
        try {
            publisher.publish(routingKey, EventEnvelope.of(eventType, data));
        } catch (RuntimeException e) {
            log.error("Could not publish {}: {}", eventType, e.getMessage());
        }
    }
}
