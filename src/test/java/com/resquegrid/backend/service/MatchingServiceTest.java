package com.resquegrid.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.dto.GridStatsDto;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.IncidentCategory;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MatchingServiceTest {

    @Mock
    private DistressRequestRepository distressRequestRepository;

    @Mock
    private EmergencyWebSocketHandler webSocketHandler;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private ResponderService responderService;

    @Mock
    private DynamicAlertService dynamicAlertService;

    private GeometryFactory geometryFactory;
    private MatchingService matchingService;

    @BeforeEach
    void setUp() {
        geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);
        matchingService = new MatchingService(
                distressRequestRepository,
                geometryFactory,
                webSocketHandler,
                objectMapper,
                responderService,
                dynamicAlertService,
                new IncidentClassificationService()
        );
    }

    @Test
    void saveDistressRequest_convertsCoordinatesClassifiesAndSaves() {
        String name = "John Doe";
        String phone = "1234567890";
        String desc = "Severe wind damage";
        UrgencyLevel urgency = UrgencyLevel.HIGH;
        double lat = 12.9716;
        double lon = 77.5946;

        Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
        DistressRequest savedRequest = new DistressRequest(name, phone, desc, urgency, IncidentCategory.GENERAL, point);
        savedRequest.setId(100L);

        when(distressRequestRepository.save(any(DistressRequest.class))).thenReturn(savedRequest);

        DistressRequest result = matchingService.saveDistressRequest(name, phone, desc, urgency, lat, lon);

        assertNotNull(result);
        assertEquals(100L, result.getId());

        ArgumentCaptor<DistressRequest> captor = ArgumentCaptor.forClass(DistressRequest.class);
        verify(distressRequestRepository, times(1)).save(captor.capture());

        DistressRequest captured = captor.getValue();
        assertEquals(name, captured.getCitizenName());
        assertEquals(phone, captured.getPhoneNumber());
        assertEquals(desc, captured.getDescription());
        assertEquals(urgency, captured.getUrgencyLevel());
        assertEquals(IncidentCategory.GENERAL, captured.getIncidentCategory());
        assertEquals(lon, captured.getLocation().getX());
        assertEquals(lat, captured.getLocation().getY());
    }

    @Test
    void saveDistressRequest_fireIncident_dispatchesSpecializedFireEngine() throws Exception {
        double lat = 12.9350;
        double lon = 77.6200;
        Point point = geometryFactory.createPoint(new Coordinate(lon, lat));

        DistressRequest savedRequest = new DistressRequest(
                "Amit Kumar", "+91-98123-45678", "Commercial building fire and smoke",
                UrgencyLevel.CRITICAL, IncidentCategory.FIRE, point
        );
        savedRequest.setId(201L);

        Responder fireEngine = new Responder("Fire Engine Bravo-2", ResponderType.FIRE_ENGINE, ResponderStatus.AVAILABLE, point, 20.0);
        fireEngine.setId(11L);

        Responder busyFireEngine = new Responder("Fire Engine Bravo-2", ResponderType.FIRE_ENGINE, ResponderStatus.BUSY, point, 20.0);
        busyFireEngine.setId(11L);
        busyFireEngine.setActiveDistressId(201L);

        when(distressRequestRepository.save(any(DistressRequest.class))).thenReturn(savedRequest);
        when(responderService.findClosestCoveringResponder(lat, lon, ResponderType.FIRE_ENGINE)).thenReturn(fireEngine);
        when(responderService.assignResponderToDistress(11L, 201L)).thenReturn(busyFireEngine);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"eventType\":\"AUTO_DISPATCH\"}");

        DistressRequest result = matchingService.saveDistressRequest(
                "Amit Kumar", "+91-98123-45678", "Commercial building fire and smoke", UrgencyLevel.CRITICAL, lat, lon
        );

        assertEquals(IncidentCategory.FIRE, result.getIncidentCategory());
        verify(responderService).findClosestCoveringResponder(lat, lon, ResponderType.FIRE_ENGINE);
        verify(responderService).assignResponderToDistress(11L, 201L);
        verify(dynamicAlertService).sendDispatchAlertAsync(eq("Fire Engine Bravo-2"), anyString(), eq(lat), eq(lon), anyString());
        verify(webSocketHandler).broadcast("{\"eventType\":\"AUTO_DISPATCH\"}");
    }

    @Test
    void autoAssignReleasedResponder_prioritizesMatchingCategoryThenFallsBack() throws Exception {
        Point respLoc = geometryFactory.createPoint(new Coordinate(77.60, 12.97));
        Responder medic = new Responder("Medic-1", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, respLoc, 15.0);
        medic.setId(5L);

        DistressRequest pendingGeneral = new DistressRequest(
                "Ravi", "9999999999", "Trapped in flood", UrgencyLevel.HIGH, IncidentCategory.DISASTER, respLoc
        );
        pendingGeneral.setId(88L);

        when(responderService.findById(5L)).thenReturn(Optional.of(medic));
        when(distressRequestRepository.findClosestUnassignedDistressCoveredByCategory(12.97, 77.60, 15000.0, "MEDICAL"))
                .thenReturn(null);
        when(distressRequestRepository.findClosestUnassignedDistressCovered(12.97, 77.60, 15000.0))
                .thenReturn(pendingGeneral);
        when(responderService.assignResponderToDistress(5L, 88L)).thenReturn(medic);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"eventType\":\"AUTO_DISPATCH\"}");

        matchingService.autoAssignReleasedResponder(5L);

        verify(distressRequestRepository).findClosestUnassignedDistressCoveredByCategory(12.97, 77.60, 15000.0, "MEDICAL");
        verify(distressRequestRepository).findClosestUnassignedDistressCovered(12.97, 77.60, 15000.0);
        verify(responderService).assignResponderToDistress(5L, 88L);
    }

    @Test
    void getGridStats_aggregatesCountsAndUtilizationCorrectly() {
        Point p = geometryFactory.createPoint(new Coordinate(77.59, 12.97));
        DistressRequest d1 = new DistressRequest("A", "111", "Fire", UrgencyLevel.CRITICAL, IncidentCategory.FIRE, p);
        d1.setId(1L);
        DistressRequest d2 = new DistressRequest("B", "222", "Medical", UrgencyLevel.HIGH, IncidentCategory.MEDICAL, p);
        d2.setId(2L);

        Responder r1 = new Responder("Unit 1", ResponderType.FIRE_ENGINE, ResponderStatus.BUSY, p, 10.0);
        r1.setId(10L);
        r1.setActiveDistressId(1L);
        Responder r2 = new Responder("Unit 2", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, p, 10.0);
        r2.setId(11L);

        when(distressRequestRepository.findAll()).thenReturn(List.of(d1, d2));
        when(responderService.findAll()).thenReturn(List.of(r1, r2));

        GridStatsDto stats = matchingService.getGridStats();

        assertEquals(2, stats.totalIncidents());
        assertEquals(1, stats.assignedIncidents());
        assertEquals(1, stats.unassignedIncidents());
        assertEquals(1, stats.criticalIncidents());
        assertEquals(1, stats.highIncidents());
        assertEquals(2, stats.totalResponders());
        assertEquals(1, stats.availableResponders());
        assertEquals(1, stats.busyResponders());
        assertEquals(50.0, stats.unitUtilizationPercent());
        assertEquals(1L, stats.incidentsByCategory().get("FIRE"));
        assertEquals(1L, stats.incidentsByCategory().get("MEDICAL"));
    }

    @Test
    void findNearbyIncidents_convertsKmToDegreesAndQueries() {
        double lat = 12.9716;
        double lon = 77.5946;
        double radiusKm = 11.1;
        double expectedDegrees = 11.1 / 111.0;

        when(distressRequestRepository.findNearbyRequests(lat, lon, expectedDegrees))
                .thenReturn(Collections.emptyList());

        List<DistressRequest> results = matchingService.findNearbyIncidents(lat, lon, radiusKm);

        assertNotNull(results);
        assertTrue(results.isEmpty());
        verify(distressRequestRepository, times(1)).findNearbyRequests(lat, lon, expectedDegrees);
    }
}
