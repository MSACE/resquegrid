package com.resquegrid.backend.model;

/**
 * Semantic emergency category inferred from distress description/transcript.
 * Maps incidents to specialized responder types for Computer-Aided Dispatch (CAD).
 */
public enum IncidentCategory {
    FIRE(ResponderType.FIRE_ENGINE),
    MEDICAL(ResponderType.AMBULANCE),
    SECURITY(ResponderType.POLICE),
    DISASTER(null),
    GENERAL(null);

    private final ResponderType preferredResponderType;

    IncidentCategory(ResponderType preferredResponderType) {
        this.preferredResponderType = preferredResponderType;
    }

    /**
     * Returns the specialized responder type best suited for this category,
     * or {@code null} when any nearby responder unit is equally appropriate.
     */
    public ResponderType getPreferredResponderType() {
        return preferredResponderType;
    }
}
