package com.resquegrid.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TranslationServiceTest {

    private TranslationService translationService;

    @BeforeEach
    void setUp() {
        translationService = new TranslationService(new ObjectMapper(), "https://example.invalid", "", "");
    }

    @Test
    void containsDevanagari_detectsHindiScript() {
        assertTrue(translationService.containsDevanagari("मेरा नाम राजेश है"));
        assertFalse(translationService.containsDevanagari("My name is Rajesh"));
        assertFalse(translationService.containsDevanagari(null));
    }

    @Test
    void transcribeAndTranslateAudio_withoutCredentials_returnsSandboxTranscript() {
        String transcript = translationService.transcribeAndTranslateAudio("https://example.com/audio.wav");
        assertTrue(transcript.contains("Devendra"));
        assertTrue(transcript.contains("12.9716"));
    }

    @Test
    void mockTranslateHindiToEnglish_extractsNamePhoneAndDisaster() {
        String hindi = "मेरा नाम राजेश है 9876543210 है यहाँ बाढ़ आ गई है";
        String english = translationService.mockTranslateHindiToEnglish(hindi);
        assertTrue(english.contains("Rajesh"));
        assertTrue(english.contains("9876543210"));
        assertTrue(english.contains("flood"));
    }

    @Test
    void parseGoogleTranslationResponse_validJsonArray_returnsCombinedText() {
        String json = "[[[\"My name is Rajesh \",\"मेरा नाम राजेश है\"],[\"fire emergency\",\"आग लग गई है\"]]]";
        String parsed = translationService.parseGoogleTranslationResponse(json, "orig");
        assertEquals("My name is Rajesh fire emergency", parsed);
    }
}
