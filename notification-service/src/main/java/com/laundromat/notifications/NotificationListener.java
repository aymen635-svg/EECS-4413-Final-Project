package com.laundromat.notifications;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class NotificationListener {

    private final NotificationService service;
    private final ObjectMapper mapper;

    public NotificationListener(NotificationService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    // Parses the raw JSON itself so no producer class names are needed here
    @RabbitListener(queues = RabbitTopology.QUEUE)
    public void onMessage(Message message) throws IOException {
        service.handle(mapper.readTree(message.getBody()));
    }
}
