package com.resquegrid.backend.dto;

import java.io.Serializable;

/**
 * Data Transfer Object representing the payload of an incoming cellular emergency voice call.
 */
public record VoiceCallPayload(
        String fromNumber,
        String callSid,
        String audioUrl,
        String speechResult,
        Double carrierLatitude,
        Double carrierLongitude
) implements Serializable {
    private static final long serialVersionUID = 1L;

    // Backward-compatible constructor for callers omitting geodata
    public VoiceCallPayload(String fromNumber, String callSid, String audioUrl, String speechResult) {
        this(fromNumber, callSid, audioUrl, speechResult, null, null);
    }
}
