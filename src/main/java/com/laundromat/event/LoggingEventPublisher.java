package com.laundromat.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used when no broker is configured. Never logs the payload. */
@Component
@ConditionalOnProperty(name = "app.events.broker", havingValue = "none", matchIfMissing = true)
public class LoggingEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingEventPublisher.class);

    @Override
    public void publish(String routingKey, EventEnvelope envelope) {
        log.info("Event {} ({}) not sent: broker disabled", envelope.eventType(), envelope.eventId());
    }
}
