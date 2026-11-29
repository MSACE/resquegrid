package com.resquegrid.backend.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * RabbitMQ Configuration for setting up cellular voice triage queues, exchanges, and Dead-Letter routing.
 */
@Configuration
public class RabbitMQConfig {

    @Value("${resquegrid.voice.queue}")
    private String queueName;

    @Value("${resquegrid.voice.exchange}")
    private String exchangeName;

    @Value("${resquegrid.voice.routingkey}")
    private String routingKey;

    @Value("${resquegrid.voice.dlq}")
    private String dlqName;

    @Value("${resquegrid.voice.dlx}")
    private String dlxName;

    @Value("${resquegrid.voice.dlq.routingkey}")
    private String dlqRoutingKey;

    /**
     * Configures the main work queue with Dead-Letter Exchange parameters.
     */
    @Bean
    public Queue voiceQueue() {
        Map<String, Object> arguments = new HashMap<>();
        // Configure DLX (Dead Letter Exchange)
        arguments.put("x-dead-letter-exchange", dlxName);
        // Configure DLQ Routing Key
        arguments.put("x-dead-letter-routing-key", dlqRoutingKey);
        // Retain messages for max 60 seconds (optional emergency TTL)
        arguments.put("x-message-ttl", 60000);
        return new Queue(queueName, true, false, false, arguments);
    }

    /**
     * Configures the direct exchange for voice payload routing.
     */
    @Bean
    public DirectExchange voiceExchange() {
        return new DirectExchange(exchangeName);
    }

    /**
     * Binds the voice queue to the voice exchange using the routing key.
     */
    @Bean
    public Binding voiceBinding(Queue voiceQueue, DirectExchange voiceExchange) {
        return BindingBuilder.bind(voiceQueue).to(voiceExchange).with(routingKey);
    }

    /**
     * Configures the Dead-Letter Queue (DLQ).
     */
    @Bean
    public Queue deadLetterQueue() {
        return new Queue(dlqName, true, false, false);
    }

    /**
     * Configures the Dead-Letter Exchange (DLX).
     */
    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(dlxName);
    }

    /**
     * Binds the DLQ to the DLX.
     */
    @Bean
    public Binding dlqBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(dlqRoutingKey);
    }

    /**
     * Standard JSON Message Converter for robust serialization/deserialization (Spring AMQP 4 / Jackson 3).
     * Restricts trusted deserialization packages to project DTOs.
     */
    @Bean
    public JacksonJsonMessageConverter messageConverter() {
        return new JacksonJsonMessageConverter("com.resquegrid.backend.dto", "java.util", "java.lang");
    }
}
