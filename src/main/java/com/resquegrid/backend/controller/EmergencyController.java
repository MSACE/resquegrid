package com.resquegrid.backend.controller;

import com.resquegrid.backend.dto.DistressRequestDto;
import com.resquegrid.backend.dto.GridStatsDto;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.service.MatchingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Emergency Coordination operations.
 * Supports CORS to enable frontend integrations.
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
     * Supports input from request parameters or validated JSON request body.
     */
    @PostMapping("/raise")
    public ResponseEntity<DistressRequest> raiseDistress(
            @RequestParam(name = "name", required = false) String nameParam,
            @RequestParam(name = "phone", required = false) String phoneParam,
            @RequestParam(name = "description", required = false) String descriptionParam,
            @RequestParam(name = "urgency", required = false) UrgencyLevel urgencyParam,
            @RequestParam(name = "latitude", required = false) Double latitudeParam,
            @RequestParam(name = "longitude", required = false) Double longitudeParam,
            @Valid @RequestBody(required = false) DistressRequestDto bodyDto) {

        String name = (nameParam != null) ? nameParam : (bodyDto != null ? bodyDto.getName() : null);
        String phone = (phoneParam != null) ? phoneParam : (bodyDto != null ? bodyDto.getPhone() : null);
        String description = (descriptionParam != null) ? descriptionParam : (bodyDto != null ? bodyDto.getDescription() : null);
        UrgencyLevel urgency = (urgencyParam != null) ? urgencyParam : (bodyDto != null ? bodyDto.getUrgency() : null);
        Double latitude = (latitudeParam != null) ? latitudeParam : (bodyDto != null ? bodyDto.getLatitude() : null);
        Double longitude = (longitudeParam != null) ? longitudeParam : (bodyDto != null ? bodyDto.getLongitude() : null);

        if (name == null || name.isBlank() || phone == null || phone.isBlank()
                || urgency == null || latitude == null || longitude == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Coordinates out of valid WGS84 range (lat [-90,90], lon [-180,180]).");
        }

        DistressRequest saved = matchingService.saveDistressRequest(
                name.trim(),
                phone.trim(),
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

        if (radiusKm <= 0) {
            throw new IllegalArgumentException("radiusKm must be greater than 0.");
        }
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

    /**
     * GET endpoint returning real-time EOC operational telemetry and fleet utilization metrics.
     */
    @GetMapping("/stats")
    public ResponseEntity<GridStatsDto> getGridStats() {
        return ResponseEntity.ok(matchingService.getGridStats());
    }
}
