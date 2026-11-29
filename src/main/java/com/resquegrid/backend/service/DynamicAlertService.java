package com.resquegrid.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Service generating automated dispatch text alerts with embedded map routing URLs.
 * Executes asynchronously using high-performance threads.
 */
@Service
public class DynamicAlertService {

    private static final Logger logger = LoggerFactory.getLogger(DynamicAlertService.class);

    /**
     * Sends an outbound SMS dispatch alert asynchronously.
     * Compiles a Google Maps routing URL explicitly.
     */
    @Async
    public void sendDispatchAlertAsync(String responderName, String phoneNumber, double latitude, double longitude, String incidentDescription) {
        boolean isVirtual = Thread.currentThread().isVirtual();
        logger.info("Starting SMS dispatch alert process on thread: {} (Virtual: {})", Thread.currentThread().getName(), isVirtual);

        // Explicitly compile the Google Maps routing URL
        String mapsUrl = "https://www.google.com/maps/dir/?api=1&destination=" + latitude + "," + longitude + "&travelmode=driving&dir_action=navigate";

        // Compile the SMS message body
        String messageBody = String.format(
                "EMERGENCY DISPATCH - ResqueGrid\n" +
                "Hello %s, you have been assigned to an incident.\n" +
                "Details: %s\n" +
                "Route to location: %s\n" +
                "Respond immediately.",
                responderName, incidentDescription, mapsUrl
        );

        // Simulate network latency / SMS gateway dispatch
        try {
            Thread.sleep(1500); // 1.5 seconds latency
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("SMS gateway dispatch interrupted: {}", e.getMessage());
            return;
        }

        // Output SMS payload to the system logs to act as mock cellular provider dispatch
        logger.info("""
                
                ============================================================
                [OUTBOUND SMS GATEWAY DISPATCH]
                To: {}
                Body:
                {}
                ============================================================
                """, phoneNumber, messageBody);
    }
}
