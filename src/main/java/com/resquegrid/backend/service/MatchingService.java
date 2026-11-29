package com.resquegrid.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.dto.GridStatsDto;
import com.resquegrid.backend.dto.WebSocketEvent;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.IncidentCategory;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.repository.DistressRequestRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service class handling emergency registration, semantic classification,
 * specialized responder CAD matching, and grid telemetry metrics.
 */
@Service
@Transactional(readOnly = true)
public class MatchingService {

    private static final Logger logger = LoggerFactory.getLogger(MatchingService.class);

    private final DistressRequestRepository distressRequestRepository;
    private final GeometryFactory geometryFactory;
    private final EmergencyWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;
    private final ResponderService responderService;
    private final DynamicAlertService dynamicAlertService;
    private final IncidentClassificationService classificationService;

    public MatchingService(DistressRequestRepository distressRequestRepository, GeometryFactory geometryFactory,
                           EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper,
                           ResponderService responderService, DynamicAlertService dynamicAlertService) {
        this(distressRequestRepository, geometryFactory, webSocketHandler, objectMapper,
                responderService, dynamicAlertService, new IncidentClassificationService());
    }

    @Autowired
    public MatchingService(DistressRequestRepository distressRequestRepository, GeometryFactory geometryFactory,
                           EmergencyWebSocketHandler webSocketHandler, ObjectMapper objectMapper,
                           ResponderService responderService, DynamicAlertService dynamicAlertService,
                           IncidentClassificationService classificationService) {
        this.distressRequestRepository = distressRequestRepository;
        this.geometryFactory = geometryFactory;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
        this.responderService = responderService;
        this.dynamicAlertService = dynamicAlertService;
        this.classificationService = classificationService;
    }

    /**
     * Classifies the incident, persists it to PostGIS, and triggers specialized CAD auto-dispatch.
     */
    @Transactional
    public DistressRequest saveDistressRequest(String citizenName, String phoneNumber, String description,
                                               UrgencyLevel urgencyLevel, double latitude, double longitude) {
        Point locationPoint = geometryFactory.createPoint(new Coordinate(longitude, latitude));
        IncidentCategory category = classificationService.classify(description);

        DistressRequest request = new DistressRequest(
                citizenName,
                phoneNumber,
                description,
                urgencyLevel,
                category,
                locationPoint
        );

        DistressRequest saved = distressRequestRepository.save(request);

        try {
            ResponderType preferredType = category.getPreferredResponderType();
            Responder closest = (preferredType != null)
                    ? responderService.findClosestCoveringResponder(latitude, longitude, preferredType)
                    : responderService.findClosestCoveringResponder(latitude, longitude);

            if (closest != null) {
                Responder updatedClosest = responderService.assignResponderToDistress(closest.getId(), saved.getId());

                dynamicAlertService.sendDispatchAlertAsync(
                        closest.getName(),
                        closest.getPhoneNumber() != null ? closest.getPhoneNumber() : "+91-98765-43210",
                        latitude,
                        longitude,
                        description
                );

                Map<String, Object> payload = new HashMap<>();
                payload.put("distress", saved);
                payload.put("responder", updatedClosest != null ? updatedClosest : closest);

                String json = objectMapper.writeValueAsString(new WebSocketEvent("AUTO_DISPATCH", payload));
                webSocketHandler.broadcast(json);
            } else {
                String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_DISTRESS", saved));
                webSocketHandler.broadcast(json);
            }
        } catch (Exception e) {
            logger.warn("Auto-dispatch or WebSocket broadcast encountered an error: {}", e.getMessage());

            try {
                String json = objectMapper.writeValueAsString(new WebSocketEvent("NEW_DISTRESS", saved));
                webSocketHandler.broadcast(json);
            } catch (Exception ex) {
                logger.error("Failed to broadcast fallback NEW_DISTRESS event: {}", ex.getMessage());
            }
        }

        return saved;
    }

    /**
     * Converts a kilometer radius to geographic degrees (1 degree ≈ 111.0 km) and retrieves nearby incidents.
     */
    public List<DistressRequest> findNearbyIncidents(double latitude, double longitude, double radiusKm) {
        double radiusDegrees = radiusKm / 111.0;
        return distressRequestRepository.findNearbyRequests(latitude, longitude, radiusDegrees);
    }

    /**
     * Retrieves all registered distress requests.
     */
    public List<DistressRequest> findAll() {
        return distressRequestRepository.findAll();
    }

    /**
     * Automatically redirects a newly released responder to the closest unassigned distress request
     * within their coverage patrol radius, prioritizing category-matched emergencies first.
     */
    @Transactional
    public void autoAssignReleasedResponder(Long responderId) {
        responderService.findById(responderId).ifPresent(responder -> {
            if (responder.getStatus() == ResponderStatus.AVAILABLE && responder.getActiveDistressId() == null) {
                Point location = responder.getLocation();
                if (location == null) {
                    return;
                }
                double longitude = location.getX();
                double latitude = location.getY();
                double coverageRadiusKm = responder.getCoverageRadiusKm() != null ? responder.getCoverageRadiusKm() : 30.0;
                double coverageRadiusMeters = coverageRadiusKm * 1000.0;

                IncidentCategory preferredCategory = mapResponderToPrimaryCategory(responder.getResponderType());
                DistressRequest closestUnassigned = null;

                if (preferredCategory != null) {
                    closestUnassigned = distressRequestRepository.findClosestUnassignedDistressCoveredByCategory(
                            latitude,
                            longitude,
                            coverageRadiusMeters,
                            preferredCategory.name()
                    );
                }
                if (closestUnassigned == null) {
                    closestUnassigned = distressRequestRepository.findClosestUnassignedDistressCovered(
                            latitude,
                            longitude,
                            coverageRadiusMeters
                    );
                }

                if (closestUnassigned != null) {
                    logger.info("Auto-redirection: Assigning freed responder {} ({}) to pending distress #{} ({})",
                            responder.getName(), responder.getResponderType(),
                            closestUnassigned.getId(), closestUnassigned.getIncidentCategory());

                    Responder updatedResponder = responderService.assignResponderToDistress(
                            responder.getId(), closestUnassigned.getId()
                    );

                    try {
                        dynamicAlertService.sendDispatchAlertAsync(
                                responder.getName(),
                                responder.getPhoneNumber() != null ? responder.getPhoneNumber() : "+91-98765-43210",
                                closestUnassigned.getLocation().getY(),
                                closestUnassigned.getLocation().getX(),
                                closestUnassigned.getDescription()
                        );
                    } catch (Exception e) {
                        logger.warn("Failed to send dispatch alert for redirected responder: {}", e.getMessage());
                    }

                    try {
                        Map<String, Object> payload = new HashMap<>();
                        payload.put("distress", closestUnassigned);
                        payload.put("responder", updatedResponder != null ? updatedResponder : responder);

                        String json = objectMapper.writeValueAsString(new WebSocketEvent("AUTO_DISPATCH", payload));
                        webSocketHandler.broadcast(json);
                    } catch (Exception e) {
                        logger.warn("Failed to broadcast WebSocket redirect event: {}", e.getMessage());
                    }
                }
            }
        });
    }

    /**
     * Computes live EOC grid analytics and fleet utilization telemetry.
     */
    public GridStatsDto getGridStats() {
        List<DistressRequest> incidents = distressRequestRepository.findAll();
        List<Responder> responders = responderService.findAll();

        Set<Long> assignedIncidentIds = responders.stream()
                .map(Responder::getActiveDistressId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());

        long totalIncidents = incidents.size();
        long assignedIncidents = incidents.stream().filter(i -> assignedIncidentIds.contains(i.getId())).count();
        long unassignedIncidents = totalIncidents - assignedIncidents;
        long criticalIncidents = incidents.stream().filter(i -> i.getUrgencyLevel() == UrgencyLevel.CRITICAL).count();
        long highIncidents = incidents.stream().filter(i -> i.getUrgencyLevel() == UrgencyLevel.HIGH).count();

        long totalResponders = responders.size();
        long availableResponders = responders.stream().filter(r -> r.getStatus() == ResponderStatus.AVAILABLE).count();
        long busyResponders = responders.stream().filter(r -> r.getStatus() == ResponderStatus.BUSY).count();
        double utilization = totalResponders > 0 ? Math.round((busyResponders * 1000.0) / totalResponders) / 10.0 : 0.0;

        Map<IncidentCategory, Long> counts = new EnumMap<>(IncidentCategory.class);
        for (IncidentCategory cat : IncidentCategory.values()) {
            counts.put(cat, 0L);
        }
        for (DistressRequest req : incidents) {
            IncidentCategory cat = req.getIncidentCategory();
            counts.put(cat, counts.getOrDefault(cat, 0L) + 1L);
        }
        Map<String, Long> categoryMap = new LinkedHashMap<>();
        counts.forEach((k, v) -> categoryMap.put(k.name(), v));

        return new GridStatsDto(
                totalIncidents,
                assignedIncidents,
                unassignedIncidents,
                criticalIncidents,
                highIncidents,
                totalResponders,
                availableResponders,
                busyResponders,
                utilization,
                categoryMap
        );
    }

    private IncidentCategory mapResponderToPrimaryCategory(ResponderType type) {
        if (type == null) return null;
        return switch (type) {
            case FIRE_ENGINE -> IncidentCategory.FIRE;
            case AMBULANCE -> IncidentCategory.MEDICAL;
            case POLICE -> IncidentCategory.SECURITY;
            case VOLUNTEER -> null;
        };
    }
}
