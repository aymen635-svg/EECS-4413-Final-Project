package com.laundromat.event;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "app.events.broker", havingValue = "rabbit")
public class RabbitConfig {

    @Bean
    public TopicExchange laundromatEvents(@Value("${app.events.exchange:laundromat.events}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    public ApplicationRunner declareRabbitTopology(RabbitAdmin admin) {
        return args -> admin.initialize();
    }
}
