package com.resquegrid.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.dto.ResponderDto;
import com.resquegrid.backend.dto.WebSocketEvent;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.repository.DistressRequestRepository;
import com.resquegrid.backend.service.MatchingService;
import com.resquegrid.backend.service.ResponderService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * REST Controller for managing Emergency Responders and dispatch assignment.
 */
@RestController
@RequestMapping("/api/v1/emergency/responders")
@CrossOrigin(origins = "*")
public class ResponderController {

    private static final Logger logger = LoggerFactory.getLogger(ResponderController.class);

    private final ResponderService responderService;
    private final DistressRequestRepository distressRequestRepository;
    private final EmergencyWebSocketHandler webSocketHandler;
    private final ObjectMapper objectMapper;
    private final MatchingService matchingService;

    @Autowired
    public ResponderController(ResponderService responderService,
                               DistressRequestRepository distressRequestRepository,
                               EmergencyWebSocketHandler webSocketHandler,
                               ObjectMapper objectMapper,
                               MatchingService matchingService) {
        this.responderService = responderService;
        this.distressRequestRepository = distressRequestRepository;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
        this.matchingService = matchingService;
    }

    /**
     * POST endpoint to register a new emergency responder node.
     * Supports validated JSON body or request query parameters.
     */
    @PostMapping("/register")
    public ResponseEntity<Responder> registerResponder(
            @RequestParam(name = "name", required = false) String nameParam,
            @RequestParam(name = "type", required = false) ResponderType typeParam,
            @RequestParam(name = "status", required = false) ResponderStatus statusParam,
            @RequestParam(name = "latitude", required = false) Double latitudeParam,
            @RequestParam(name = "longitude", required = false) Double longitudeParam,
            @RequestParam(name = "coverageRadiusKm", required = false) Double coverageParam,
            @Valid @RequestBody(required = false) ResponderDto bodyDto) {

        String name = (nameParam != null) ? nameParam : (bodyDto != null ? bodyDto.getName() : null);
        ResponderType type = (typeParam != null) ? typeParam : (bodyDto != null ? bodyDto.getResponderType() : null);
        ResponderStatus status = (statusParam != null) ? statusParam : (bodyDto != null ? bodyDto.getStatus() : null);
        Double latitude = (latitudeParam != null) ? latitudeParam : (bodyDto != null ? bodyDto.getLatitude() : null);
        Double longitude = (longitudeParam != null) ? longitudeParam : (bodyDto != null ? bodyDto.getLongitude() : null);
        Double coverageRadiusKm = (coverageParam != null) ? coverageParam : (bodyDto != null ? bodyDto.getCoverageRadiusKm() : null);

        if (name == null || name.isBlank() || type == null || status == null || latitude == null || longitude == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Coordinates out of valid WGS84 range (lat [-90,90], lon [-180,180]).");
        }

        Responder saved = responderService.saveResponder(
                name.trim(),
                type,
                status,
                latitude,
                longitude,
                coverageRadiusKm
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    /**
     * GET endpoint to query closest available responders to coordinates.
     */
    @GetMapping("/nearest")
    public ResponseEntity<List<Responder>> getNearestAvailableResponders(
            @RequestParam("latitude") double latitude,
            @RequestParam("longitude") double longitude,
            @RequestParam(name = "limit", defaultValue = "3") int limit) {

        List<Responder> nearest = responderService.findNearestAvailableResponders(latitude, longitude, limit);
        return ResponseEntity.ok(nearest);
    }

    /**
     * GET endpoint to list all responders for geospatial map visualizations.
     */
    @GetMapping("/all")
    public ResponseEntity<List<Responder>> getAllResponders() {
        return ResponseEntity.ok(responderService.findAll());
    }

    /**
     * POST endpoint to resolve the responder's active incident, mark them AVAILABLE,
     * and automatically redirect them to the next pending distress request in range.
     */
    @PostMapping("/{id}/release")
    @Transactional
    public ResponseEntity<Responder> releaseResponder(@PathVariable("id") Long id) {
        Optional<Responder> optionalResponder = responderService.findById(id);
        if (optionalResponder.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        Responder responder = optionalResponder.get();
        Long distressId = responder.getActiveDistressId();

        if (distressId != null) {
            logger.info("Resolving incident #{} handled by responder #{}", distressId, id);
            try {
                distressRequestRepository.deleteById(distressId);
            } catch (Exception ex) {
                logger.warn("Failed to delete distress request #{}: {}", distressId, ex.getMessage());
            }

            try {
                String json = objectMapper.writeValueAsString(new WebSocketEvent("DELETE_DISTRESS", distressId));
                webSocketHandler.broadcast(json);
            } catch (Exception ex) {
                logger.warn("Failed to broadcast DELETE_DISTRESS event: {}", ex.getMessage());
            }
        }

        Responder released = responderService.releaseResponder(id);
        if (released == null) {
            return ResponseEntity.notFound().build();
        }

        matchingService.autoAssignReleasedResponder(id);

        Responder updated = responderService.findById(id).orElse(released);
        return ResponseEntity.ok(updated);
    }

    /**
     * POST endpoint to manually assign a responder to a distress request.
     */
    @PostMapping("/{id}/assign")
    public ResponseEntity<Responder> assignResponder(
            @PathVariable("id") Long id,
            @RequestParam("distressId") Long distressId) {

        DistressRequest distress = distressRequestRepository.findById(distressId).orElse(null);
        if (distress == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        Responder assigned = responderService.assignResponderToDistress(id, distressId);
        if (assigned == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("distress", distress);
            payload.put("responder", assigned);

            String json = objectMapper.writeValueAsString(new WebSocketEvent("AUTO_DISPATCH", payload));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            logger.warn("Failed to broadcast manual dispatch WebSocket event: {}", e.getMessage());
        }

        return ResponseEntity.ok(assigned);
    }
}
