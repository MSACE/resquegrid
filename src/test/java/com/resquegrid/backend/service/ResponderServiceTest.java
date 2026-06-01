package com.resquegrid.backend.service;

import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.repository.ResponderRepository;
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
public class ResponderServiceTest {

    @Mock
    private ResponderRepository responderRepository;

    @Mock
    private com.resquegrid.backend.config.EmergencyWebSocketHandler webSocketHandler;

    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    private GeometryFactory geometryFactory;
    private ResponderService responderService;

    @BeforeEach
    void setUp() {
        geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        responderService = new ResponderService(responderRepository, geometryFactory, webSocketHandler, objectMapper);
    }

    @Test
    void saveResponder_convertsCoordinatesAndSaves() {
        // Arrange
        String name = "Fire Truck A";
        ResponderType type = ResponderType.FIRE_ENGINE;
        ResponderStatus status = ResponderStatus.AVAILABLE;
        double lat = 12.9716;
        double lon = 77.5946;
        double radius = 15.0;

        Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
        Responder saved = new Responder(name, type, status, point, radius);
        saved.setId(500L);

        when(responderRepository.save(any(Responder.class))).thenReturn(saved);

        // Act
        Responder result = responderService.saveResponder(name, type, status, lat, lon, radius);

        // Assert
        assertNotNull(result);
        assertEquals(500L, result.getId());

        ArgumentCaptor<Responder> captor = ArgumentCaptor.forClass(Responder.class);
        verify(responderRepository, times(1)).save(captor.capture());

        Responder captured = captor.getValue();
        assertEquals(name, captured.getName());
        assertEquals(type, captured.getResponderType());
        assertEquals(status, captured.getStatus());
        assertEquals(lon, captured.getLocation().getX()); // Longitude (X)
        assertEquals(lat, captured.getLocation().getY()); // Latitude (Y)
        assertEquals(radius, captured.getCoverageRadiusKm());
    }

    @Test
    void findNearestAvailableResponders_queriesRepository() {
        // Arrange
        double lat = 12.9716;
        double lon = 77.5946;
        int limit = 5;

        when(responderRepository.findNearestAvailableResponders(lat, lon, limit))
                .thenReturn(Collections.emptyList());

        // Act
        List<Responder> results = responderService.findNearestAvailableResponders(lat, lon, limit);

        // Assert
        assertNotNull(results);
        assertTrue(results.isEmpty());
        verify(responderRepository, times(1)).findNearestAvailableResponders(lat, lon, limit);
    }
}
