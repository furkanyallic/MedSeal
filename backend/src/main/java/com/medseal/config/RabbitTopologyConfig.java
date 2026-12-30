package com.medseal.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitTopologyConfig {

    @Value("${medseal.messaging.exchange}")
    private String telemetryExchange;

    @Value("${medseal.messaging.queue}")
    private String telemetryQueue;

    @Value("${medseal.messaging.routing-key}")
    private String routingKey;

    @Value("${medseal.messaging.dlx}")
    private String deadLetterExchange;

    @Value("${medseal.messaging.dlq}")
    private String deadLetterQueue;

    @Bean
    public DirectExchange telemetryExchange() {
        return new DirectExchange(telemetryExchange, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(deadLetterExchange, true, false);
    }

    @Bean
    public Queue telemetryIngestQueue() {
        return QueueBuilder.durable(telemetryQueue)
                .withArgument("x-dead-letter-exchange", deadLetterExchange)
                .withArgument("x-dead-letter-routing-key", routingKey)
                .build();
    }

    @Bean
    public Queue telemetryDeadLetterQueue() {
        return QueueBuilder.durable(deadLetterQueue).build();
    }

    @Bean
    public Binding telemetryBinding() {
        return BindingBuilder.bind(telemetryIngestQueue())
                .to(telemetryExchange())
                .with(routingKey);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(telemetryDeadLetterQueue())
                .to(deadLetterExchange())
                .with(routingKey);
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
