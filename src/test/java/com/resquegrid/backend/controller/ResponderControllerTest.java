package com.resquegrid.backend.controller;

import com.resquegrid.backend.model.Responder;
import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import com.resquegrid.backend.service.ResponderService;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ResponderControllerTest {

    @Mock
    private ResponderService responderService;

    @InjectMocks
    private ResponderController responderController;

    private Responder sampleResponder;

    @BeforeEach
    void setUp() {
        sampleResponder = new Responder();
        sampleResponder.setId(10L);
        sampleResponder.setName("Ambulance Unit 1");
        sampleResponder.setResponderType(ResponderType.AMBULANCE);
        sampleResponder.setStatus(ResponderStatus.AVAILABLE);
    }

    @Test
    void registerResponder_withValidParameters_returnsCreated() {
        // Arrange
        when(responderService.saveResponder(
                anyString(), any(ResponderType.class), any(ResponderStatus.class), anyDouble(), anyDouble(), anyDouble()
        )).thenReturn(sampleResponder);

        // Act
        ResponseEntity<Responder> response = responderController.registerResponder(
                "Ambulance Unit 1", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, 12.9716, 77.5946, 15.0, null
        );

        // Assert
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Ambulance Unit 1", response.getBody().getName());
        verify(responderService, times(1)).saveResponder(
                "Ambulance Unit 1", ResponderType.AMBULANCE, ResponderStatus.AVAILABLE, 12.9716, 77.5946, 15.0
        );
    }

    @Test
    void registerResponder_withMissingParameters_returnsBadRequest() {
        // Act & Assert
        ResponseEntity<Responder> response = responderController.registerResponder(
                null, null, null, null, null, null, null
        );
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void getNearestAvailableResponders_returnsList() {
        // Arrange
        when(responderService.findNearestAvailableResponders(12.9716, 77.5946, 3))
                .thenReturn(Collections.singletonList(sampleResponder));

        // Act
        ResponseEntity<List<Responder>> response = responderController.getNearestAvailableResponders(
                12.9716, 77.5946, 3
        );

        // Assert
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("Ambulance Unit 1", response.getBody().get(0).getName());
    }
}
