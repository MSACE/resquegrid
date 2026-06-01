package com.resquegrid.backend.service;

import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import com.resquegrid.backend.repository.DistressRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MatchingServiceTest {

    @Mock
    private DistressRequestRepository distressRequestRepository;

    @Mock
    private com.resquegrid.backend.config.EmergencyWebSocketHandler webSocketHandler;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Mock
    private ResponderService responderService;

    private GeometryFactory geometryFactory;
    private MatchingService matchingService;

    @BeforeEach
    void setUp() {
        geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        matchingService = new MatchingService(distressRequestRepository, geometryFactory, webSocketHandler, objectMapper, responderService);
    }

    @Test
    void saveDistressRequest_convertsCoordinatesAndSaves() {
        // Arrange
        String name = "John Doe";
        String phone = "1234567890";
        String desc = "Severe wind damage";
        UrgencyLevel urgency = UrgencyLevel.HIGH;
        double lat = 12.9716;
        double lon = 77.5946;

        Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
        DistressRequest savedRequest = new DistressRequest(name, phone, desc, urgency, point);
        savedRequest.setId(100L);

        when(distressRequestRepository.save(any(DistressRequest.class))).thenReturn(savedRequest);

        // Act
        DistressRequest result = matchingService.saveDistressRequest(name, phone, desc, urgency, lat, lon);

        // Assert
        assertNotNull(result);
        assertEquals(100L, result.getId());
        
        ArgumentCaptor<DistressRequest> captor = ArgumentCaptor.forClass(DistressRequest.class);
        verify(distressRequestRepository, times(1)).save(captor.capture());
        
        DistressRequest captured = captor.getValue();
        assertEquals(name, captured.getCitizenName());
        assertEquals(phone, captured.getPhoneNumber());
        assertEquals(desc, captured.getDescription());
        assertEquals(urgency, captured.getUrgencyLevel());
        assertEquals(lon, captured.getLocation().getX()); // Longitude (X)
        assertEquals(lat, captured.getLocation().getY()); // Latitude (Y)
    }

    @Test
    void findNearbyIncidents_convertsKmToDegreesAndQueries() {
        // Arrange
        double lat = 12.9716;
        double lon = 77.5946;
        double radiusKm = 11.1;
        double expectedDegrees = 11.1 / 111.0; // 0.1 degree

        when(distressRequestRepository.findNearbyRequests(lat, lon, expectedDegrees))
                .thenReturn(Collections.emptyList());

        // Act
        List<DistressRequest> results = matchingService.findNearbyIncidents(lat, lon, radiusKm);

        // Assert
        assertNotNull(results);
        assertTrue(results.isEmpty());
        verify(distressRequestRepository, times(1)).findNearbyRequests(lat, lon, expectedDegrees);
    }
}
