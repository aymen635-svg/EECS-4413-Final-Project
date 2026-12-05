package com.laundromat.event;

public interface EventPublisher {
    void publish(String routingKey, EventEnvelope envelope);
}