package com.laundromat.event;

public interface DomainEvent {
    String eventType();
    String routingKey();
}
