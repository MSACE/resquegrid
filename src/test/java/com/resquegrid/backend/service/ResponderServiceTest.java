package com.resquegrid.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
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
    private EmergencyWebSocketHandler webSocketHandler;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private RescueUnitTrackingService trackingService;

    private GeometryFactory geometryFactory;
    private ResponderService responderService;

    @BeforeEach
    void setUp() {
        geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        responderService = new ResponderService(responderRepository, geometryFactory, webSocketHandler, objectMapper, trackingService);
    }

    @Test
    void saveResponder_convertsCoordinatesSavesAndSyncsRedis() {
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

        Responder result = responderService.saveResponder(name, type, status, lat, lon, radius);

        assertNotNull(result);
        assertEquals(500L, result.getId());

        ArgumentCaptor<Responder> captor = ArgumentCaptor.forClass(Responder.class);
        verify(responderRepository, times(1)).save(captor.capture());

        Responder captured = captor.getValue();
        assertEquals(name, captured.getName());
        assertEquals(type, captured.getResponderType());
        assertEquals(status, captured.getStatus());
        assertEquals(lon, captured.getLocation().getX());
        assertEquals(lat, captured.getLocation().getY());
        assertEquals(radius, captured.getCoverageRadiusKm());

        verify(trackingService, times(1)).updateRescueUnitLocation("500", lat, lon);
    }

    @Test
    void findClosestCoveringResponder_fallsBackToGeneralWhenSpecializedMissing() {
        double lat = 12.9716;
        double lon = 77.5946;
        Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
        Responder police = new Responder("Patrol-1", ResponderType.POLICE, ResponderStatus.AVAILABLE, point, 20.0);

        when(responderRepository.findClosestCoveringResponderByType(lat, lon, "FIRE_ENGINE")).thenReturn(null);
        when(responderRepository.findClosestCoveringResponder(lat, lon)).thenReturn(police);

        Responder resolved = responderService.findClosestCoveringResponder(lat, lon, ResponderType.FIRE_ENGINE);

        assertNotNull(resolved);
        assertEquals("Patrol-1", resolved.getName());
        verify(responderRepository).findClosestCoveringResponderByType(lat, lon, "FIRE_ENGINE");
        verify(responderRepository).findClosestCoveringResponder(lat, lon);
    }

    @Test
    void findNearestAvailableResponders_queriesRepository() {
        double lat = 12.9716;
        double lon = 77.5946;
        int limit = 5;

        when(responderRepository.findNearestAvailableResponders(lat, lon, limit))
                .thenReturn(Collections.emptyList());

        List<Responder> results = responderService.findNearestAvailableResponders(lat, lon, limit);

        assertNotNull(results);
        assertTrue(results.isEmpty());
        verify(responderRepository, times(1)).findNearestAvailableResponders(lat, lon, limit);
    }
}
