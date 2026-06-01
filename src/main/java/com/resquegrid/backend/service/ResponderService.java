package com.resquegrid.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.dto.WebSocketEvent;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.repository.ResponderRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service class handling Dispatching and Responder Tracking coordination.
 */
@Service
@Transactional(readOnly = true)
public class ResponderService {

    private final ResponderRepository responderRepository;
    private final GeometryFactory geometryFactory;
    private final EmergencyWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;

    @Autowired
    public ResponderService(ResponderRepository responderRepository, GeometryFactory geometryFactory,
                            EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper) {
        this.responderRepository = responderRepository;
        this.geometryFactory = geometryFactory;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
    }

    /**
     * Converts coordinate values into a JTS Point and saves the responder with custom coverage.
     */
    @Transactional
    public Responder saveResponder(String name, ResponderType responderType, ResponderStatus status, double latitude, double longitude, Double coverageRadiusKm) {
        Point locationPoint = geometryFactory.createPoint(new Coordinate(longitude, latitude));
        
        Responder responder = new Responder(
                name,
                responderType,
                status,
                locationPoint,
                coverageRadiusKm
        );

        Responder saved = responderRepository.save(responder);

        // Broadcast real-time WebSocket alert
        try {
            String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_RESPONDER", saved));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            System.err.println("Failed to broadcast WebSocket NEW_RESPONDER event: " + e.getMessage());
        }

        return saved;
    }

    /**
     * Retrieves K-NN nearest available responders to a specific geographic center.
     */
    public List<Responder> findNearestAvailableResponders(double latitude, double longitude, int limit) {
        return responderRepository.findNearestAvailableResponders(latitude, longitude, limit);
    }

    /**
     * Finds the closest available responder whose coverage patrol radius covers a coordinate.
     */
    public Responder findClosestCoveringResponder(double latitude, double longitude) {
        return responderRepository.findClosestCoveringResponder(latitude, longitude);
    }

    /**
     * Safe transactional update of responder availability status (e.g. marking BUSY on dispatch).
     */
    @Transactional
    public void updateResponderStatus(Long id, ResponderStatus status) {
        responderRepository.findById(id).ifPresent(r -> {
            r.setStatus(status);
            responderRepository.save(r);
        });
    }

    /**
     * Persistently assigns an available responder to an emergency distress request.
     */
    @Transactional
    public Responder assignResponderToDistress(Long responderId, Long distressId) {
        return responderRepository.findById(responderId).map(r -> {
            r.setStatus(ResponderStatus.BUSY);
            r.setActiveDistressId(distressId);
            Responder saved = responderRepository.save(r);
            broadcastResponderUpdate(saved);
            return saved;
        }).orElse(null);
    }

    /**
     * Releases a busy responder, making them available again.
     */
    @Transactional
    public Responder releaseResponder(Long responderId) {
        return responderRepository.findById(responderId).map(r -> {
            r.setStatus(ResponderStatus.AVAILABLE);
            r.setActiveDistressId(null);
            Responder saved = responderRepository.save(r);
            broadcastResponderUpdate(saved);
            return saved;
        }).orElse(null);
    }

    private void broadcastResponderUpdate(Responder responder) {
        try {
            String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_RESPONDER", responder));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            System.err.println("Failed to broadcast WebSocket responder update event: " + e.getMessage());
        }
    }

    /**
     * Retrieves all responders in the registry for dashboard visualization.
     */
    public List<Responder> findAll() {
        return responderRepository.findAll();
    }
}
