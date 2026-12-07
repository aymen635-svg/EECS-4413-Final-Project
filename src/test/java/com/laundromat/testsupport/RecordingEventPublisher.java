package com.laundromat.testsupport;

import com.laundromat.event.EventEnvelope;
import com.laundromat.event.EventPublisher;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RecordingEventPublisher implements EventPublisher {

    public record Sent(String routingKey, EventEnvelope envelope) {}

    private final List<Sent> sent = new CopyOnWriteArrayList<>();

    @Override
    public void publish(String routingKey, EventEnvelope envelope) {
        sent.add(new Sent(routingKey, envelope));
    }

    public List<Sent> all() { return List.copyOf(sent); }

    public List<Sent> ofType(String eventType) {
        return sent.stream().filter(s -> s.envelope().eventType().equals(eventType)).toList();
    }

    @TestConfiguration
    public static class Config {
        @Bean
        @Primary
        public RecordingEventPublisher recordingEventPublisher() {
            return new RecordingEventPublisher();
        }
    }
}
