package com.laundromat.notifications;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitTopology {

    public static final String EXCHANGE = "laundromat.events";
    public static final String QUEUE = "notification-service.events";
    public static final String DLX = "laundromat.events.dlx";
    public static final String DLQ = "notification-service.dlq";

    @Bean TopicExchange eventsExchange() { 
        return new TopicExchange(EXCHANGE, true, false); 
    }

    @Bean DirectExchange deadLetterExchange() { 
        return new DirectExchange(DLX, true, false);
     }

    @Bean Queue notificationQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", DLQ)
                .build();
    }

    @Bean Queue deadLetterQueue() { return QueueBuilder.durable(DLQ).build(); }

    // Only the events this service cares about
    @Bean Binding reservationCreatedBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with("reservation.created");
    }

    @Bean Binding paymentCompletedBinding() {
        return BindingBuilder.bind(notificationQueue()).to(eventsExchange()).with("payment.completed");
    }

    @Bean Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(DLQ);
    }
}
