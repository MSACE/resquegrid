package com.resquegrid.backend.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resquegrid.backend.config.EmergencyWebSocketHandler;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.repository.DistressRequestRepository;
import com.resquegrid.backend.service.MatchingService;
import com.resquegrid.backend.service.ResponderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ResponderControllerTest {

    @Mock
    private ResponderService responderService;

    @Mock
    private DistressRequestRepository distressRequestRepository;

    @Mock
    private EmergencyWebSocketHandler webSocketHandler;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private MatchingService matchingService;

    private ResponderController responderController;
    private Responder sampleResponder;

    @BeforeEach
    void setUp() {
        responderController = new ResponderController(
                responderService,
                distressRequestRepository,
                webSocketHandler,
                objectMapper,
                matchingService
        );
        sampleResponder = new Responder();
        sampleResponder.setId(10L);
        sampleResponder.setName("Ambulance Unit 1");
        sampleResponder.setResponderType(ResponderType.AMBULANCE);
        sampleResponder.setStatus(ResponderStatus.AVAILABLE);
    }

    @Test
    void registerResponder_withValidParameters_returnsCreated() {
        when(responderService.saveResponder(
                anyString(), any(ResponderType.class), any(ResponderStatus.class), anyDouble(), anyDouble(), anyDouble()
        )).thenReturn(sampleResponder);

        ResponseEntity<Responder> response = responderController.registerResponder(
                "Ambulance Unit 1", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, 12.9716, 77.5946, 15.0, null
        );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Ambulance Unit 1", response.getBody().getName());
        verify(responderService, times(1)).saveResponder(
                "Ambulance Unit 1", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, 12.9716, 77.5946, 15.0
        );
    }

    @Test
    void registerResponder_withMissingParameters_returnsBadRequest() {
        ResponseEntity<Responder> response = responderController.registerResponder(
                null, null, null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void getNearestAvailableResponders_returnsList() {
        when(responderService.findNearestAvailableResponders(12.9716, 77.5946, 3))
                .thenReturn(Collections.singletonList(sampleResponder));

        ResponseEntity<List<Responder>> response = responderController.getNearestAvailableResponders(
                12.9716, 77.5946, 3
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("Ambulance Unit 1", response.getBody().get(0).getName());
    }

    @Test
    void releaseResponder_deletesResolvedDistressAndTriggersRedirection() throws Exception {
        Responder busy = new Responder();
        busy.setId(10L);
        busy.setName("Ambulance Unit 1");
        busy.setStatus(ResponderStatus.BUSY);
        busy.setActiveDistressId(77L);

        when(responderService.findById(10L)).thenReturn(Optional.of(busy)).thenReturn(Optional.of(sampleResponder));
        when(responderService.releaseResponder(10L)).thenReturn(sampleResponder);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"eventType\":\"DELETE_DISTRESS\"}");

        ResponseEntity<Responder> response = responderController.releaseResponder(10L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(distressRequestRepository).deleteById(77L);
        verify(webSocketHandler).broadcast("{\"eventType\":\"DELETE_DISTRESS\"}");
        verify(matchingService).autoAssignReleasedResponder(10L);
    }

    @Test
    void assignResponder_withMissingDistress_returnsBadRequest() {
        when(distressRequestRepository.findById(999L)).thenReturn(Optional.empty());
        ResponseEntity<Responder> response = responderController.assignResponder(10L, 999L);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void assignResponder_withValidDistress_assignsAndBroadcasts() throws Exception {
        DistressRequest distress = new DistressRequest();
        distress.setId(55L);

        when(distressRequestRepository.findById(55L)).thenReturn(Optional.of(distress));
        when(responderService.assignResponderToDistress(10L, 55L)).thenReturn(sampleResponder);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"eventType\":\"AUTO_DISPATCH\"}");

        ResponseEntity<Responder> response = responderController.assignResponder(10L, 55L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(webSocketHandler).broadcast("{\"eventType\":\"AUTO_DISPATCH\"}");
    }
}
