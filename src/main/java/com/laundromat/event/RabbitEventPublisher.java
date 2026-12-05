package com.laundromat.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.events.broker", havingValue = "rabbit")
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;
    private final String exchange;

    public RabbitEventPublisher(RabbitTemplate rabbit, ObjectMapper mapper,@Value("${app.events.exchange:laundromat.events}") String exchange) {
        this.rabbit = rabbit;
        this.mapper = mapper;
        this.exchange = exchange;
    }

    @Override
    public void publish(String routingKey, EventEnvelope envelope) {
        byte[] body;
        try {
            body = mapper.writeValueAsBytes(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise " + envelope.eventType(), e);
        }
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding("UTF-8");
        props.setMessageId(envelope.eventId());
        props.setType(envelope.eventType());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        rabbit.send(exchange, routingKey, new Message(body, props));
    }
}
