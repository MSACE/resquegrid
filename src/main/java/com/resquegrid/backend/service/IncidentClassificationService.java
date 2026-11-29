package com.resquegrid.backend.service;

import com.resquegrid.backend.model.IncidentCategory;
import com.resquegrid.backend.model.ResponderType;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Rule-based NLP classifier that infers the emergency {@link IncidentCategory}
 * and preferred {@link ResponderType} from free-text distress descriptions or voice transcripts.
 */
@Service
public class IncidentClassificationService {

    private static final List<String> FIRE_KEYWORDS = List.of(
            "fire", "smoke", "flame", "burning", "burn", "explosion", "blast", "gas leak", "short circuit", "aag", "आग"
    );

    private static final List<String> MEDICAL_KEYWORDS = List.of(
            "medical", "heart", "cardiac", "breathing", "unconscious", "collapsed", "collapse",
            "injury", "injured", "bleeding", "accident", "crash", "ambulance", "patient", "fracture", "दुर्घटना"
    );

    private static final List<String> SECURITY_KEYWORDS = List.of(
            "crime", "theft", "robbery", "assault", "fight", "riot", "weapon", "threat",
            "suspicious", "attack", "intruder", "police", "harassment", "kidnap"
    );

    private static final List<String> DISASTER_KEYWORDS = List.of(
            "flood", "earthquake", "landslide", "cyclone", "water-logging", "waterlogging",
            "trapped", "evacuation", "baad", "bhukamp", "बाढ़", "भूकंप"
    );

    /**
     * Classifies an emergency description into a semantic {@link IncidentCategory}.
     */
    public IncidentCategory classify(String description) {
        if (description == null || description.isBlank()) {
            return IncidentCategory.GENERAL;
        }
        String lower = description.toLowerCase();

        if (containsAny(lower, FIRE_KEYWORDS)) {
            return IncidentCategory.FIRE;
        }
        if (containsAny(lower, MEDICAL_KEYWORDS)) {
            return IncidentCategory.MEDICAL;
        }
        if (containsAny(lower, SECURITY_KEYWORDS)) {
            return IncidentCategory.SECURITY;
        }
        if (containsAny(lower, DISASTER_KEYWORDS)) {
            return IncidentCategory.DISASTER;
        }
        return IncidentCategory.GENERAL;
    }

    /**
     * Resolves the preferred specialized {@link ResponderType} for a description,
     * or {@code null} if general nearest-unit dispatch applies.
     */
    public ResponderType resolvePreferredResponderType(String description) {
        return classify(description).getPreferredResponderType();
    }

    private boolean containsAny(String text, List<String> keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }
}
