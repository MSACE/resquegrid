package com.resquegrid.backend.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration class exposing standard Jackson ObjectMapper to resolve dependency conflicts.
 */
@Configuration
public class JacksonConfig {

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        // Register any required modules (like JavaTimeModule) if needed in future
        return mapper;
    }
}
