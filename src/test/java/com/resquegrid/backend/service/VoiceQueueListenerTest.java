package com.resquegrid.backend.service;

import com.resquegrid.backend.dto.VoiceCallPayload;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoiceQueueListenerTest {

    @Mock
    private MatchingService matchingService;

    @Mock
    private TranslationService translationService;

    private VoiceQueueListener listener;

    @BeforeEach
    void setUp() {
        listener = new VoiceQueueListener(matchingService, translationService);
    }

    @Test
    void processVoiceCall_parsesStructuredSpeechAndPersists() {
        String speech = "My name is Priya Patel my phone number is 9845123456 building fire at 12.9350, 77.6200 critical danger";
        VoiceCallPayload payload = new VoiceCallPayload("+91-99999-00000", "CA101", "http://example.com/a.wav", speech);

        DistressRequest saved = new DistressRequest();
        saved.setId(42L);
        when(translationService.containsDevanagari(speech)).thenReturn(false);
        when(matchingService.saveDistressRequest(anyString(), anyString(), anyString(), any(), anyDouble(), anyDouble()))
                .thenReturn(saved);

        listener.processVoiceCall(payload);

        verify(matchingService).saveDistressRequest(
                eq("Priya Patel"),
                eq("9845123456"),
                contains("building fire"),
                eq(UrgencyLevel.CRITICAL),
                eq(12.9350),
                eq(77.6200)
        );
    }

    @Test
    void processVoiceCall_prefersCarrierCoordinatesWhenProvided() {
        String speech = "[Citizen: Devendra] Severe flood emergency";
        VoiceCallPayload payload = new VoiceCallPayload("+91-98765-43210", "CA102", "", speech, 13.0827, 80.2707);

        DistressRequest saved = new DistressRequest();
        saved.setId(43L);
        when(translationService.containsDevanagari(speech)).thenReturn(false);
        when(matchingService.saveDistressRequest(anyString(), anyString(), anyString(), any(), anyDouble(), anyDouble()))
                .thenReturn(saved);

        listener.processVoiceCall(payload);

        verify(matchingService).saveDistressRequest(
                eq("Devendra"),
                eq("+91-98765-43210"),
                eq("Severe flood emergency"),
                eq(UrgencyLevel.CRITICAL),
                eq(13.0827),
                eq(80.2707)
        );
    }

    @Test
    void processVoiceCall_onPersistenceFailure_routesToDlq() {
        VoiceCallPayload payload = new VoiceCallPayload("+91-98765-43210", "CA103", "", "Help fire 12.9716, 77.5946");
        when(translationService.containsDevanagari(anyString())).thenReturn(false);
        when(matchingService.saveDistressRequest(anyString(), anyString(), anyString(), any(), anyDouble(), anyDouble()))
                .thenThrow(new RuntimeException("DB unavailable"));

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.processVoiceCall(payload));
    }
}
