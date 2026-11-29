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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Service class handling Dispatching and Responder Tracking coordination.
 */
@Service
@Transactional(readOnly = true)
public class ResponderService {

    private static final Logger logger = LoggerFactory.getLogger(ResponderService.class);

    private final ResponderRepository responderRepository;
    private final GeometryFactory geometryFactory;
    private final EmergencyWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;
    private final RescueUnitTrackingService trackingService;

    public ResponderService(ResponderRepository responderRepository, GeometryFactory geometryFactory,
                            EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper) {
        this(responderRepository, geometryFactory, webSocketHandler, objectMapper, null);
    }

    @Autowired
    public ResponderService(ResponderRepository responderRepository, GeometryFactory geometryFactory,
                            EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper,
                            RescueUnitTrackingService trackingService) {
        this.responderRepository = responderRepository;
        this.geometryFactory = geometryFactory;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
        this.trackingService = trackingService;
    }

    /**
     * Converts coordinate values into a JTS Point, persists the responder, and syncs Redis Geohash cache.
     */
    @Transactional
    public Responder saveResponder(String name, ResponderType responderType, ResponderStatus status,
                                   double latitude, double longitude, Double coverageRadiusKm) {
        Point locationPoint = geometryFactory.createPoint(new Coordinate(longitude, latitude));

        Responder responder = new Responder(
                name,
                responderType,
                status,
                locationPoint,
                coverageRadiusKm
        );

        Responder saved = responderRepository.save(responder);

        syncRedisLocation(saved, status == ResponderStatus.AVAILABLE);

        try {
            String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_RESPONDER", saved));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            logger.warn("Failed to broadcast WebSocket NEW_RESPONDER event: {}", e.getMessage());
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
     * Specialized CAD search: prioritizes the closest available responder matching {@code preferredType}
     * within coverage range, falling back to the closest available responder of any type if none match.
     */
    public Responder findClosestCoveringResponder(double latitude, double longitude, ResponderType preferredType) {
        if (preferredType != null) {
            Responder specialized = responderRepository.findClosestCoveringResponderByType(
                    latitude, longitude, preferredType.name()
            );
            if (specialized != null) {
                logger.info("Specialized CAD match found: {} [{}]", specialized.getName(), preferredType);
                return specialized;
            }
            logger.info("No available {} unit within range; falling back to nearest general responder.", preferredType);
        }
        return responderRepository.findClosestCoveringResponder(latitude, longitude);
    }

    /**
     * Safe transactional update of responder availability status.
     */
    @Transactional
    public void updateResponderStatus(Long id, ResponderStatus status) {
        responderRepository.findById(id).ifPresent(r -> {
            r.setStatus(status);
            Responder saved = responderRepository.save(r);
            syncRedisLocation(saved, status == ResponderStatus.AVAILABLE);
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
            syncRedisLocation(saved, false);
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
            syncRedisLocation(saved, true);
            broadcastResponderUpdate(saved);
            return saved;
        }).orElse(null);
    }

    private void syncRedisLocation(Responder responder, boolean available) {
        if (trackingService == null || responder == null || responder.getId() == null) {
            return;
        }
        try {
            String unitId = String.valueOf(responder.getId());
            if (available && responder.getLocation() != null) {
                trackingService.updateRescueUnitLocation(
                        unitId,
                        responder.getLocation().getY(),
                        responder.getLocation().getX()
                );
            } else {
                trackingService.removeRescueUnit(unitId);
            }
        } catch (Exception e) {
            logger.debug("Redis geo cache sync skipped (cache unavailable): {}", e.getMessage());
        }
    }

    private void broadcastResponderUpdate(Responder responder) {
        try {
            String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_RESPONDER", responder));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            logger.warn("Failed to broadcast WebSocket responder update event: {}", e.getMessage());
        }
    }

    /**
     * Retrieves all responders in the registry for dashboard visualization.
     */
    public List<Responder> findAll() {
        return responderRepository.findAll();
    }

    /**
     * Find a responder by ID.
     */
    public Optional<Responder> findById(Long id) {
        return responderRepository.findById(id);
    }
}
