package com.resquegrid.backend.service;

import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.dto.WebSocketEvent;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.repository.DistressRequestRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * Service class handling coordination matching and registration business logic.
 */
@Service
@Transactional(readOnly = true)
public class MatchingService {

    private final DistressRequestRepository distressRequestRepository;
    private final GeometryFactory geometryFactory;
    private final EmergencyWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;
    private final ResponderService responderService;

    @Autowired
    public MatchingService(DistressRequestRepository distressRequestRepository, GeometryFactory geometryFactory,
                           EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper,
                           ResponderService responderService) {
        this.distressRequestRepository = distressRequestRepository;
        this.geometryFactory = geometryFactory;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
        this.responderService = responderService;
    }

    /**
     * Converts coordinates into a JTS Point and saves a new distress request to the database.
     */
    @Transactional
    public DistressRequest saveDistressRequest(String citizenName, String phoneNumber, String description,
                                               UrgencyLevel urgencyLevel, double latitude, double longitude) {
        // Construct the geometry point with standard (longitude, latitude) coordinate order
        Point locationPoint = geometryFactory.createPoint(new Coordinate(longitude, latitude));
        
        DistressRequest request = new DistressRequest(
                citizenName,
                phoneNumber,
                description,
                urgencyLevel,
                locationPoint
        );

        DistressRequest saved = distressRequestRepository.save(request);

        // AUTONOMOUS SEARCH: Detect closest available responder whose coverage radius covers the distress
        try {
            Responder closest = responderService.findClosestCoveringResponder(latitude, longitude);
            
            if (closest != null) {
                // Auto Dispatch: Persistently link responder to distress and mark as BUSY
                Responder updatedClosest = responderService.assignResponderToDistress(closest.getId(), saved.getId());

                // Package the auto-dispatch payload
                Map<String, Object> payload = new HashMap<>();
                payload.put("distress", saved);
                payload.put("responder", updatedClosest != null ? updatedClosest : closest);

                String json = objectMapper.writeValueAsString(new WebSocketEvent("AUTO_DISPATCH", payload));
                webSocketHandler.broadcast(json);
            } else {
                // Fallback to standard broadcast if no unit is covering this sector
                String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_DISTRESS", saved));
                webSocketHandler.broadcast(json);
            }
        } catch (Exception e) {
            System.err.println("Failed to broadcast WebSocket event: " + e.getMessage());
            
            // Safe fallback broadcast
            try {
                String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_DISTRESS", saved));
                webSocketHandler.broadcast(json);
            } catch (Exception ex) {
                System.err.println("Failed to broadcast safe fallback event: " + ex.getMessage());
            }
        }

        return saved;
    }

    /**
     * Converts a kilometer radius to geographic degrees (1 degree ≈ 111.0 km) and retrieves nearby incidents.
     */
    public List<DistressRequest> findNearbyIncidents(double latitude, double longitude, double radiusKm) {
        // Convert kilometers to degrees
        double radiusDegrees = radiusKm / 111.0;
        
        return distressRequestRepository.findNearbyRequests(latitude, longitude, radiusDegrees);
    }

    /**
     * Retrieves all registered distress requests.
     */
    public List<DistressRequest> findAll() {
        return distressRequestRepository.findAll();
    }
}
