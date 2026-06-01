package com.resquegrid.backend.controller;

import com.resquegrid.backend.dto.ResponderDto;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.service.ResponderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for managing Emergency Responders and dispatch assignment.
 */
@RestController
@RequestMapping("/api/v1/emergency/responders")
@CrossOrigin(origins = "*")
public class ResponderController {

    private final ResponderService responderService;
    private final com.resquegrid.backend.repository.DistressRequestRepository distressRequestRepository;
    private final com.resquegrid.backend.config.EmergencyWebSocketHandler webSocketHandler;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Autowired
    public ResponderController(ResponderService responderService,
                               com.resquegrid.backend.repository.DistressRequestRepository distressRequestRepository,
                               com.resquegrid.backend.config.EmergencyWebSocketHandler webSocketHandler,
                               com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        this.responderService = responderService;
        this.distressRequestRepository = distressRequestRepository;
        this.webSocketHandler = webSocketHandler;
        this.objectMapper = objectMapper;
    }

    /**
     * POST endpoint to register a new emergency responder node.
     * Supports request body (JSON) or query parameters.
     */
    @PostMapping("/register")
    public ResponseEntity<Responder> registerResponder(
            @RequestParam(name = "name", required = false) String nameParam,
            @RequestParam(name = "type", required = false) ResponderType typeParam,
            @RequestParam(name = "status", required = false) ResponderStatus statusParam,
            @RequestParam(name = "latitude", required = false) Double latitudeParam,
            @RequestParam(name = "longitude", required = false) Double longitudeParam,
            @RequestParam(name = "coverageRadiusKm", required = false) Double coverageParam,
            @RequestBody(required = false) ResponderDto bodyDto) {

        // Fallback strategy: check request parameters first, then check JSON body DTO
        String name = (nameParam != null) ? nameParam : (bodyDto != null ? bodyDto.getName() : null);
        ResponderType type = (typeParam != null) ? typeParam : (bodyDto != null ? bodyDto.getResponderType() : null);
        ResponderStatus status = (statusParam != null) ? statusParam : (bodyDto != null ? bodyDto.getStatus() : null);
        Double latitude = (latitudeParam != null) ? latitudeParam : (bodyDto != null ? bodyDto.getLatitude() : null);
        Double longitude = (longitudeParam != null) ? longitudeParam : (bodyDto != null ? bodyDto.getLongitude() : null);
        Double coverageRadiusKm = (coverageParam != null) ? coverageParam : (bodyDto != null ? bodyDto.getCoverageRadiusKm() : null);

        // Validation for required fields
        if (name == null || type == null || status == null || latitude == null || longitude == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        Responder saved = responderService.saveResponder(
                name,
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
     * POST endpoint to manually release a responder (marks them AVAILABLE and activeDistressId = null).
     */
    @PostMapping("/{id}/release")
    public ResponseEntity<Responder> releaseResponder(@PathVariable("id") Long id) {
        Responder released = responderService.releaseResponder(id);
        if (released == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(released);
    }

    /**
     * POST endpoint to manually assign a responder to a distress request.
     */
    @PostMapping("/{id}/assign")
    public ResponseEntity<Responder> assignResponder(
            @PathVariable("id") Long id,
            @RequestParam("distressId") Long distressId) {
        
        com.resquegrid.backend.model.DistressRequest distress = distressRequestRepository.findById(distressId).orElse(null);
        if (distress == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        Responder assigned = responderService.assignResponderToDistress(id, distressId);
        if (assigned == null) {
            return ResponseEntity.notFound().build();
        }

        // Broadcast AUTO_DISPATCH event so all open operator panels draw the route and sync instantly!
        try {
            java.util.Map<String, Object> payload = new java.util.HashMap<>();
            payload.put("distress", distress);
            payload.put("responder", assigned);

            String json = objectMapper.writeValueAsString(new com.resquegrid.backend.dto.WebSocketEvent("AUTO_DISPATCH", payload));
            webSocketHandler.broadcast(json);
        } catch (Exception e) {
            System.err.println("Failed to broadcast manual dispatch WebSocket event: " + e.getMessage());
        }

        return ResponseEntity.ok(assigned);
    }
}
