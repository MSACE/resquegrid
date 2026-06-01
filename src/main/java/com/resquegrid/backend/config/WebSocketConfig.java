package com.resquegrid.backend.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Configuration class enabling Spring WebSockets.
 */
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final EmergencyWebSocketHandler emergencyWebSocketHandler;

    @Autowired
    public WebSocketConfig(EmergencyWebSocketHandler emergencyWebSocketHandler) {
        this.emergencyWebSocketHandler = emergencyWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Expose a live web socket stream under /ws/emergency with wildcard CORS allowed
        registry.addHandler(emergencyWebSocketHandler, "/ws/emergency")
                .setAllowedOrigins("*");
    }
}
