package com.resquegrid.backend.controller;

import com.resquegrid.backend.dto.VoiceCallPayload;
import com.resquegrid.backend.service.TranslationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller handling inbound cellular voice calls and callbacks from telephony webhooks.
 */
@RestController
@RequestMapping("/api/v1/voice")
@CrossOrigin(origins = "*")
public class VoiceEmergencyController {

    private static final Logger logger = LoggerFactory.getLogger(VoiceEmergencyController.class);

    private final RabbitTemplate rabbitTemplate;
    private final TranslationService translationService;

    @Value("${resquegrid.voice.exchange}")
    private String exchangeName;

    @Value("${resquegrid.voice.routingkey}")
    private String routingKey;

    @Autowired
    public VoiceEmergencyController(RabbitTemplate rabbitTemplate, TranslationService translationService) {
        this.rabbitTemplate = rabbitTemplate;
        this.translationService = translationService;
    }

    /**
     * Webhook triggered when the cellular call is first received.
     * Returns TwiML XML payload instructing the telephony provider to gather speech.
     */
    @PostMapping(value = "/handle-call", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> handleCall() {
        String twiml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Response>
                    <Gather input="speech" action="/api/v1/voice/callback" method="POST" timeout="5">
                        <Say>Welcome to ResqueGrid emergency services. Please state your name and describe your emergency.</Say>
                    </Gather>
                    <Say>We did not receive your statement. Please call back if you still need assistance. Goodbye.</Say>
                </Response>
                """;
        return ResponseEntity.ok(twiml);
    }

    /**
     * Webhook callback triggered after the caller finishes speaking.
     * Captures call metadata, wraps into a VoiceCallPayload, and publishes it asynchronously to RabbitMQ.
     */
    @PostMapping(value = "/callback", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> callback(
            @RequestParam(value = "From", required = false, defaultValue = "UNKNOWN") String from,
            @RequestParam(value = "CallSid", required = false, defaultValue = "UNKNOWN-SID") String callSid,
            @RequestParam(value = "RecordingUrl", required = false, defaultValue = "http://example.com/recording.wav") String recordingUrl,
            @RequestParam(value = "SpeechResult", required = false, defaultValue = "") String speechResult,
            @RequestParam(value = "FromLatitude", required = false) Double carrierLatitude,
            @RequestParam(value = "FromLongitude", required = false) Double carrierLongitude
    ) {
        VoiceCallPayload payload = new VoiceCallPayload(
                from,
                callSid,
                recordingUrl,
                speechResult,
                carrierLatitude,
                carrierLongitude
        );

        rabbitTemplate.convertAndSend(exchangeName, routingKey, payload);

        String twiml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <Response>
                    <Say>Thank you. Your emergency request has been received and is being dispatched to the nearest rescue unit immediately.</Say>
                </Response>
                """;
        return ResponseEntity.ok(twiml);
    }

    /**
     * Simulation endpoint to directly submit a JSON voice call payload.
     * Auto-detects Hindi Devanagari script and translates it to English before queue dispatch.
     */
    @PostMapping(value = "/simulate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> simulateVoiceCall(@RequestBody VoiceCallPayload payload) {
        String speech = payload.speechResult();

        if (translationService.containsDevanagari(speech)) {
            logger.info("Devanagari script detected in simulated call [{}]. Auto-translating...", payload.callSid());
            speech = translationService.translateHindiToEnglish(speech);
        }

        VoiceCallPayload translatedPayload = new VoiceCallPayload(
                payload.fromNumber(),
                payload.callSid(),
                payload.audioUrl(),
                speech,
                payload.carrierLatitude(),
                payload.carrierLongitude()
        );

        rabbitTemplate.convertAndSend(exchangeName, routingKey, translatedPayload);
        return ResponseEntity.ok("Call payload published successfully to queue for processing.");
    }

    /**
     * Translates Hindi emergency transcripts to English.
     */
    @PostMapping(value = "/translate", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> translateText(@RequestBody Map<String, String> request) {
        String inputText = request.get("text");
        if (inputText == null || inputText.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        String translated = translationService.translateHindiToEnglish(inputText);

        Map<String, String> response = new HashMap<>();
        response.put("translatedText", translated);
        return ResponseEntity.ok(response);
    }
}
