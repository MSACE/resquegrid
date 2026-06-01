package com.resquegrid.backend.controller;

import com.resquegrid.backend.dto.DistressRequestDto;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.service.MatchingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Emergency Coordination operations.
 * Supports CORS to enable local frontend integrations.
 */
@RestController
@RequestMapping("/api/v1/emergency")
@CrossOrigin(origins = "*")
public class EmergencyController {

    private final MatchingService matchingService;

    @Autowired
    public EmergencyController(MatchingService matchingService) {
        this.matchingService = matchingService;
    }

    /**
     * POST endpoint to register a new distress node.
     * Supports input from request parameters or request body (JSON).
     */
    @PostMapping("/raise")
    public ResponseEntity<DistressRequest> raiseDistress(
            @RequestParam(name = "name", required = false) String nameParam,
            @RequestParam(name = "phone", required = false) String phoneParam,
            @RequestParam(name = "description", required = false) String descriptionParam,
            @RequestParam(name = "urgency", required = false) UrgencyLevel urgencyParam,
            @RequestParam(name = "latitude", required = false) Double latitudeParam,
            @RequestParam(name = "longitude", required = false) Double longitudeParam,
            @RequestBody(required = false) DistressRequestDto bodyDto) {

        // Fallback strategy: check request parameters first, then check JSON body DTO
        String name = (nameParam != null) ? nameParam : (bodyDto != null ? bodyDto.getName() : null);
        String phone = (phoneParam != null) ? phoneParam : (bodyDto != null ? bodyDto.getPhone() : null);
        String description = (descriptionParam != null) ? descriptionParam : (bodyDto != null ? bodyDto.getDescription() : null);
        UrgencyLevel urgency = (urgencyParam != null) ? urgencyParam : (bodyDto != null ? bodyDto.getUrgency() : null);
        Double latitude = (latitudeParam != null) ? latitudeParam : (bodyDto != null ? bodyDto.getLatitude() : null);
        Double longitude = (longitudeParam != null) ? longitudeParam : (bodyDto != null ? bodyDto.getLongitude() : null);

        // Validation for required fields
        if (name == null || phone == null || urgency == null || latitude == null || longitude == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        DistressRequest saved = matchingService.saveDistressRequest(
                name,
                phone,
                description,
                urgency,
                latitude,
                longitude
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    /**
     * GET endpoint to query nearby distress requests based on latitude, longitude, and radius (in km).
     */
    @GetMapping("/nearby")
    public ResponseEntity<List<DistressRequest>> getNearbyIncidents(
            @RequestParam("latitude") double latitude,
            @RequestParam("longitude") double longitude,
            @RequestParam(name = "radiusKm", defaultValue = "10.0") double radiusKm) {

        List<DistressRequest> nearby = matchingService.findNearbyIncidents(latitude, longitude, radiusKm);
        return ResponseEntity.ok(nearby);
    }

    /**
     * GET endpoint to retrieve all registered distress requests.
     */
    @GetMapping("/all")
    public ResponseEntity<List<DistressRequest>> getAllRequests() {
        return ResponseEntity.ok(matchingService.findAll());
    }
}
