package com.resquegrid.backend.controller;

import com.resquegrid.backend.dto.DistressRequestDto;
import com.resquegrid.backend.dto.GridStatsDto;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.service.MatchingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class EmergencyControllerTest {

    @Mock
    private MatchingService matchingService;

    @InjectMocks
    private EmergencyController emergencyController;

    private DistressRequest sampleRequest;

    @BeforeEach
    void setUp() {
        sampleRequest = new DistressRequest();
        sampleRequest.setId(1L);
        sampleRequest.setCitizenName("John Doe");
        sampleRequest.setPhoneNumber("1234567890");
        sampleRequest.setDescription("Power outage");
        sampleRequest.setUrgencyLevel(UrgencyLevel.HIGH);
    }

    @Test
    void raiseDistress_withValidParameters_returnsCreated() {
        // Arrange
        when(matchingService.saveDistressRequest(
                anyString(), anyString(), anyString(), any(UrgencyLevel.class), anyDouble(), anyDouble()
        )).thenReturn(sampleRequest);

        // Act
        ResponseEntity<DistressRequest> response = emergencyController.raiseDistress(
                "John Doe", "1234567890", "Power outage", UrgencyLevel.HIGH, 12.9716, 77.5946, null
        );

        // Assert
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("John Doe", response.getBody().getCitizenName());
        verify(matchingService, times(1)).saveDistressRequest(
                "John Doe", "1234567890", "Power outage", UrgencyLevel.HIGH, 12.9716, 77.5946
        );
    }

    @Test
    void raiseDistress_withMissingParameters_returnsBadRequest() {
        // Act & Assert
        ResponseEntity<DistressRequest> response = emergencyController.raiseDistress(
                null, null, null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void getNearbyIncidents_returnsList() {
        // Arrange
        when(matchingService.findNearbyIncidents(12.9716, 77.5946, 5.0))
                .thenReturn(Collections.singletonList(sampleRequest));

        // Act
        ResponseEntity<List<DistressRequest>> response = emergencyController.getNearbyIncidents(
                12.9716, 77.5946, 5.0
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("John Doe", response.getBody().get(0).getCitizenName());
    }

    @Test
    void raiseDistress_withOutOfRangeCoordinates_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () ->
                emergencyController.raiseDistress("John", "9999999999", "Help", UrgencyLevel.HIGH, 95.0, 77.5, null)
        );
    }

    @Test
    void getGridStats_returnsStatsPayload() {
        GridStatsDto dto = new GridStatsDto(4, 2, 2, 1, 2, 3, 1, 2, 66.7, Map.of("FIRE", 1L));
        when(matchingService.getGridStats()).thenReturn(dto);

        ResponseEntity<GridStatsDto> response = emergencyController.getGridStats();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(4, response.getBody().totalIncidents());
        assertEquals(66.7, response.getBody().unitUtilizationPercent());
    }
}
