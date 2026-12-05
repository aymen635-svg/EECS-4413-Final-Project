package com.laundromat.event;

/** Implemented by every event that is forwarded to the message broker. */
public interface DomainEvent {
    String eventType();   // Example "ReservationCreated"
    String routingKey();  // Example "reservation.created"
}