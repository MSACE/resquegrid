package com.resquegrid.backend.service;

import com.resquegrid.backend.model.IncidentCategory;
import com.resquegrid.backend.model.ResponderType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IncidentClassificationServiceTest {

    private IncidentClassificationService classificationService;

    @BeforeEach
    void setUp() {
        classificationService = new IncidentClassificationService();
    }

    @Test
    void classify_fireDescription_returnsFireAndFireEngine() {
        String desc = "Commercial structure fire with heavy smoke and gas leak at 5th block.";
        assertEquals(IncidentCategory.FIRE, classificationService.classify(desc));
        assertEquals(ResponderType.FIRE_ENGINE, classificationService.resolvePreferredResponderType(desc));
    }

    @Test
    void classify_medicalDescription_returnsMedicalAndAmbulance() {
        String desc = "Elderly patient collapsed with cardiac breathing difficulty.";
        assertEquals(IncidentCategory.MEDICAL, classificationService.classify(desc));
        assertEquals(ResponderType.AMBULANCE, classificationService.resolvePreferredResponderType(desc));
    }

    @Test
    void classify_securityDescription_returnsSecurityAndPolice() {
        String desc = "Robbery and assault reported near main market.";
        assertEquals(IncidentCategory.SECURITY, classificationService.classify(desc));
        assertEquals(ResponderType.POLICE, classificationService.resolvePreferredResponderType(desc));
    }

    @Test
    void classify_disasterDescription_returnsDisasterAndNullPreferredType() {
        String desc = "Heavy flash flood and water-logging, immediate evacuation needed.";
        assertEquals(IncidentCategory.DISASTER, classificationService.classify(desc));
        assertNull(classificationService.resolvePreferredResponderType(desc));
    }

    @Test
    void classify_nullOrUnknown_returnsGeneral() {
        assertEquals(IncidentCategory.GENERAL, classificationService.classify(null));
        assertEquals(IncidentCategory.GENERAL, classificationService.classify("   "));
        assertEquals(IncidentCategory.GENERAL, classificationService.classify("Unknown distress beacon"));
    }
}
