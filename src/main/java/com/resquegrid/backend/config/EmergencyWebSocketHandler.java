package com.resquegrid.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * High-concurrency WebSocket handler for broadcasting real-time emergency events.
 * Explicitly leverages Java 21 Virtual Threads to handle concurrent text writes non-blockingly.
 */
@Component
public class EmergencyWebSocketHandler extends TextWebSocketHandler {

    private static final Logger logger = LoggerFactory.getLogger(EmergencyWebSocketHandler.class);
    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();
    
    // Explicitly leverage Java 21 Virtual Threads for high-concurrency broadcasts.
    // Allocates a lightweight thread-per-task for each socket transmission.
    private final ExecutorService broadcastExecutor = Executors.newVirtualThreadPerTaskExecutor();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
    }

    /**
     * Broadcasts a JSON message to all connected console sessions concurrently.
     * Each write is allocated to its own virtual thread, ensuring slow clients
     * do not block or bottleneck other grid receivers.
     */
    public void broadcast(String message) {
        TextMessage textMessage = new TextMessage(message);
        
        for (WebSocketSession session : sessions) {
            if (session.isOpen()) {
                broadcastExecutor.submit(() -> {
                    try {
                        // Synchronize on session to prevent concurrent write exceptions
                        synchronized (session) {
                            session.sendMessage(textMessage);
                        }
                    } catch (IOException e) {
                        logger.warn("Failed to send WebSocket broadcast to session {}: {}", session.getId(), e.getMessage());
                    }
                });
            }
        }
    }
}
