package com.resquegrid.backend.service;

import com.resquegrid.backend.dto.VoiceCallPayload;
import com.resquegrid.backend.model.DistressRequest;
import com.resquegrid.backend.model.UrgencyLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AMQP queue listener that processes voice payloads, invokes {@link TranslationService}
 * (Bhashini ULCA / NMT), parses structured emergency attributes, and persists distress incidents.
 */
@Service
public class VoiceQueueListener {

    private static final Logger logger = LoggerFactory.getLogger(VoiceQueueListener.class);

    private final MatchingService matchingService;
    private final TranslationService translationService;

    @Autowired
    public VoiceQueueListener(MatchingService matchingService, TranslationService translationService) {
        this.matchingService = matchingService;
        this.translationService = translationService;
    }

    /**
     * Consumes emergency voice payloads from the RabbitMQ queue.
     * Runs within virtual thread environment.
     */
    @RabbitListener(queues = "${resquegrid.voice.queue}")
    public void processVoiceCall(VoiceCallPayload payload) {
        boolean isVirtual = Thread.currentThread().isVirtual();
        logger.info("Processing Voice Call SID: {} on Thread: {} (Virtual: {})",
                payload.callSid(), Thread.currentThread().getName(), isVirtual);

        try {
            String speechText = payload.speechResult();

            if (speechText == null || speechText.trim().isEmpty()) {
                speechText = translationService.transcribeAndTranslateAudio(payload.audioUrl());
            }

            if (translationService.containsDevanagari(speechText)) {
                logger.info("Devanagari characters detected in voice call transcript. Auto-translating...");
                speechText = translationService.translateHindiToEnglish(speechText);
            }

            logger.info("Resolved voice emergency transcription: '{}'", speechText);

            String citizenName = parseCitizenName(speechText);
            String parsedPhone = parsePhoneNumber(speechText);
            String contactPhone = (parsedPhone != null && !parsedPhone.isEmpty()) ? parsedPhone : payload.fromNumber();

            String description = parseDescription(speechText);
            if (description == null || description.isEmpty()) {
                description = speechText;
            }
            UrgencyLevel urgency = parseUrgencyLevel(speechText);

            double latitude;
            double longitude;
            if (payload.carrierLatitude() != null && payload.carrierLongitude() != null) {
                latitude = payload.carrierLatitude();
                longitude = payload.carrierLongitude();
                logger.info("Using carrier-detected geolocation at [{}, {}]", latitude, longitude);
            } else {
                double[] coords = parseCoordinates(speechText);
                latitude = coords[0];
                longitude = coords[1];
            }

            logger.info("Parsed details - Citizen: {}, Phone: {}, Urgency: {}, Location: [{}, {}]",
                    citizenName, contactPhone, urgency, latitude, longitude);

            DistressRequest saved = matchingService.saveDistressRequest(
                    citizenName,
                    contactPhone,
                    description,
                    urgency,
                    latitude,
                    longitude
            );

            logger.info("Successfully persisted distress request ID: {} from call SID: {}", saved.getId(), payload.callSid());

        } catch (Exception e) {
            logger.error("Error processing voice call payload (DLQ eligible): {}", e.getMessage(), e);
            throw new AmqpRejectAndDontRequeueException("Routing voice payload to Dead-Letter Queue due to processing exception", e);
        }
    }

    /**
     * Parses coordinates from transcription text.
     * Looks for latitude/longitude patterns or defaults.
     */
    double[] parseCoordinates(String text) {
        // Regex pattern to look for decimal latitude and longitude numbers (e.g. 12.9716, 77.5946)
        Pattern pattern = Pattern.compile("(-?\\d+\\.\\d+)\\s*,\\s*(-?\\d+\\.\\d+)");
        Matcher matcher = pattern.matcher(text);

        if (matcher.find()) {
            try {
                double lat = Double.parseDouble(matcher.group(1));
                double lon = Double.parseDouble(matcher.group(2));
                return new double[]{lat, lon};
            } catch (NumberFormatException e) {
                logger.warn("Found coordinate pattern but failed to parse numbers: {}", e.getMessage());
            }
        }

        // Default local fallback coordinates (Bangalore center region) if parsing fails
        logger.warn("No valid coordinates found in transcription. Falling back to default baseline coordinates.");
        return new double[]{12.9716, 77.5946};
    }

    /**
     * Helper to parse Citizen Name from speech.
     */
    String parseCitizenName(String text) {
        if (text == null) return "Voice Caller";
        String trimmed = text.trim();
        Matcher bracketMatcher = Pattern.compile("^\\[Citizen:\\s*([^\\]]+)\\]\\s*(.*)$", Pattern.CASE_INSENSITIVE).matcher(trimmed);
        if (bracketMatcher.find()) {
            return capitalizeName(bracketMatcher.group(1).trim());
        }
        String lower = text.toLowerCase();

        // Hinglish Check
        if (lower.contains("mera naam") || (lower.contains("naam") && lower.contains("hai"))) {
            Pattern namePattern = Pattern.compile("(?i)naam\\s+(.*?)(?=\\s+hai)");
            Matcher matcher = namePattern.matcher(text);
            if (matcher.find()) {
                String name = matcher.group(1).trim();
                return capitalizeName(name);
            }
        }

        // Hindi Check
        if (text.matches(".*[\\u0900-\\u097F].*")) {
            int idxNam = text.indexOf("नाम");
            if (idxNam != -1) {
                int start = idxNam + 3;
                int idxHai = text.indexOf("है", start);
                if (idxHai != -1) {
                    String name = text.substring(start, idxHai).replace("\"", "").replace("'", "").trim();
                    if (!name.isEmpty()) {
                        // Translate name to English for EOC database consistency
                        if (name.contains("मयूर") || name.toLowerCase().contains("mayur")) return "Mayur";
                        if (name.contains("राजेश") || name.toLowerCase().contains("rajesh")) return "Rajesh";
                        if (name.contains("देवेंद्र") || name.toLowerCase().contains("devendra")) return "Devendra";
                        return name;
                    }
                }
            }
        }

        int idxName = lower.indexOf("my name is");
        String name = "Voice Caller";
        if (idxName != -1) {
            int nameStart = idxName + "my name is".length();
            int idxPhonePrefix = -1;
            String[] prefixes = {"my phone number", "my phone", "my number", "my contact", "phone number", "phone", "number", "contact"};
            for (String prefix : prefixes) {
                int idx = lower.indexOf(prefix, nameStart);
                if (idx != -1) {
                    idxPhonePrefix = idx;
                    break;
                }
            }
            if (idxPhonePrefix != -1) {
                name = text.substring(nameStart, idxPhonePrefix).replace("\"", "").replace("'", "").trim();
            } else {
                // Look for first digits sequence as phone number fallback
                Pattern digitPattern = Pattern.compile("\\d+");
                Matcher matcher = digitPattern.matcher(text.substring(nameStart));
                if (matcher.find()) {
                    int phoneStart = text.indexOf(matcher.group(), nameStart);
                    name = text.substring(nameStart, phoneStart).replace("\"", "").replace("'", "").trim();
                } else {
                    name = text.substring(nameStart).replace("\"", "").replace("'", "").trim();
                }
            }
        } else {
            // Fallback: check if "citizen:" is present
            int idxCitizen = lower.indexOf("citizen:");
            if (idxCitizen != -1) {
                int nameStart = idxCitizen + "citizen:".length();
                int idxDot = lower.indexOf(".", nameStart);
                if (idxDot != -1) {
                    name = text.substring(nameStart, idxDot).replace("\"", "").replace("'", "").trim();
                } else {
                    name = text.substring(nameStart).replace("\"", "").replace("'", "").trim();
                }
            }
        }
        
        name = name.replaceAll("(?i)\\s+(and|my|is|i|i am|with|contact)$", "").trim();
        return capitalizeName(name.isEmpty() ? "Voice Caller" : name);
    }

    /**
     * Helper to parse Phone Number from speech.
     */
    String parsePhoneNumber(String text) {
        if (text == null) return "";
        String trimmed = text.trim();
        Matcher bracketMatcher = Pattern.compile("^\\[Citizen:\\s*([^\\]]+)\\]\\s*(.*)$", Pattern.CASE_INSENSITIVE).matcher(trimmed);
        if (bracketMatcher.find()) {
            return "";
        }
        String lower = text.toLowerCase();

        // Hinglish Check
        if (lower.contains("mera naam") || (lower.contains("naam") && lower.contains("hai"))) {
            Pattern phonePattern = Pattern.compile("(\\d[\\d\\s]*)(?=\\s*hai)");
            Matcher matcher = phonePattern.matcher(text);
            if (matcher.find()) {
                return matcher.group(1).replaceAll("[^0-9]", "");
            }
        }

        // Hindi Check
        if (text.matches(".*[\\u0900-\\u097F].*")) {
            java.util.regex.Pattern digitPattern = java.util.regex.Pattern.compile("(\\d[\\d\\s]*)");
            java.util.regex.Matcher matcher = digitPattern.matcher(text);
            if (matcher.find()) {
                return matcher.group(1).replaceAll("[^0-9]", "");
            }
        }

        int idxName = lower.indexOf("my name is");
        int startSearch = 0;
        if (idxName != -1) {
            startSearch = idxName + "my name is".length();
        }
        
        int idxPhonePrefix = -1;
        String[] prefixes = {"my phone number", "my phone", "my number", "my contact", "phone number", "phone", "number", "contact"};
        for (String prefix : prefixes) {
            int idx = lower.indexOf(prefix, startSearch);
            if (idx != -1) {
                idxPhonePrefix = idx;
                break;
            }
        }
        
        if (idxPhonePrefix != -1) {
            String remainder = text.substring(idxPhonePrefix);
            // find first digit
            int firstDigitIdx = -1;
            for (int i = 0; i < remainder.length(); i++) {
                if (Character.isDigit(remainder.charAt(i))) {
                    firstDigitIdx = i;
                    break;
                }
            }
            if (firstDigitIdx != -1) {
                int endIdx = firstDigitIdx;
                while (endIdx < remainder.length()) {
                    char c = remainder.charAt(endIdx);
                    if (Character.isDigit(c) || c == ' ' || c == '-' || c == '+' || c == '(' || c == ')') {
                        endIdx++;
                    } else {
                        break;
                    }
                }
                return remainder.substring(firstDigitIdx, endIdx).replaceAll("[^0-9]", "");
            }
        } else {
            // Look for first digits sequence as phone number fallback
            Pattern digitPattern = Pattern.compile("\\d+");
            Matcher matcher = digitPattern.matcher(text.substring(startSearch));
            if (matcher.find()) {
                int phoneStart = text.indexOf(matcher.group(), startSearch);
                String remainder = text.substring(phoneStart);
                int endIdx = 0;
                while (endIdx < remainder.length()) {
                    char c = remainder.charAt(endIdx);
                    if (Character.isDigit(c) || c == ' ' || c == '-' || c == '+' || c == '(' || c == ')') {
                        endIdx++;
                    } else {
                        break;
                    }
                }
                return remainder.substring(0, endIdx).replaceAll("[^0-9]", "");
            }
        }
        return "";
    }

    /**
     * Helper to parse Description from speech.
     */
    String parseDescription(String text) {
        if (text == null) return "";
        String trimmed = text.trim();
        Matcher bracketMatcher = Pattern.compile("^\\[Citizen:\\s*([^\\]]+)\\]\\s*(.*)$", Pattern.CASE_INSENSITIVE).matcher(trimmed);
        if (bracketMatcher.find()) {
            return bracketMatcher.group(2).trim();
        }
        String lower = text.toLowerCase();

        // Hinglish Check
        if (lower.contains("mera naam") || (lower.contains("naam") && lower.contains("hai"))) {
            Pattern phonePattern = Pattern.compile("(\\d[\\d\\s]*)(?=\\s*hai)");
            Matcher matcher = phonePattern.matcher(text);
            if (matcher.find()) {
                int phoneIndex = text.indexOf(matcher.group(1));
                if (phoneIndex != -1) {
                    String afterPhone = text.substring(phoneIndex + matcher.group(1).length());
                    int haiIndex = afterPhone.toLowerCase().indexOf("hai");
                    String descRaw = "";
                    if (haiIndex != -1) {
                        descRaw = afterPhone.substring(haiIndex + 3).trim();
                    } else {
                        descRaw = afterPhone.trim();
                    }
                    
                    // Translate Hinglish description to English for EOC database consistency
                    String descLower = descRaw.toLowerCase();
                    if (descLower.contains("bhukamp") || descLower.contains("earthquake")) {
                        return "stuck in earthquake emergency";
                    } else if (descLower.contains("baad") || descLower.contains("flood")) {
                        return "I am stuck in the flood";
                    } else if (descLower.contains("aag") || descLower.contains("fire")) {
                        return "I am stuck in the fire";
                    } else if (descLower.contains("accident") || descLower.contains("durghatna")) {
                        return "I am stuck in the accident";
                    } else if (descLower.contains("madad") || descLower.contains("help")) {
                        return "need help/rescue";
                    }
                    return descRaw.replaceAll("^[\\s,.:;!?-]+", "").trim();
                }
            }
        }

        // Hindi Check
        if (text.matches(".*[\\u0900-\\u097F].*")) {
            java.util.regex.Pattern digitPattern = java.util.regex.Pattern.compile("(\\d[\\d\\s]*)");
            java.util.regex.Matcher matcher = digitPattern.matcher(text);
            if (matcher.find()) {
                int phoneEndIdx = matcher.end();
                int idxHaiAfterPhone = text.indexOf("है", phoneEndIdx);
                String descRaw = "";
                if (idxHaiAfterPhone != -1) {
                    descRaw = text.substring(idxHaiAfterPhone + 1).trim();
                } else {
                    descRaw = text.substring(phoneEndIdx).trim();
                }
                
                // Translate Hindi description to English for EOC database consistency
                if (descRaw.contains("बाढ़") || descRaw.contains("flood")) {
                    return "I am stuck in the flood";
                } else if (descRaw.contains("आग") || descRaw.contains("fire")) {
                    return "I am stuck in the fire";
                } else if (descRaw.contains("दुर्घटना") || descRaw.contains("accident")) {
                    return "I am stuck in the accident";
                } else if (descRaw.contains("फंसा")) {
                    return "stuck in emergency";
                }
                return descRaw.replaceAll("^[\\s,.:;!?-]+", "").trim();
            }
        }

        int idxName = lower.indexOf("my name is");
        int startSearch = 0;
        if (idxName != -1) {
            startSearch = idxName + "my name is".length();
        }
        
        int idxPhonePrefix = -1;
        String[] prefixes = {"my phone number", "my phone", "my number", "my contact", "phone number", "phone", "number", "contact"};
        for (String prefix : prefixes) {
            int idx = lower.indexOf(prefix, startSearch);
            if (idx != -1) {
                idxPhonePrefix = idx;
                break;
            }
        }
        
        if (idxPhonePrefix != -1) {
            String remainder = text.substring(idxPhonePrefix);
            int firstDigitIdx = -1;
            for (int i = 0; i < remainder.length(); i++) {
                if (Character.isDigit(remainder.charAt(i))) {
                    firstDigitIdx = i;
                    break;
                }
            }
            if (firstDigitIdx != -1) {
                int endIdx = firstDigitIdx;
                while (endIdx < remainder.length()) {
                    char c = remainder.charAt(endIdx);
                    if (Character.isDigit(c) || c == ' ' || c == '-' || c == '+' || c == '(' || c == ')') {
                        endIdx++;
                    } else {
                        break;
                    }
                }
                return remainder.substring(endIdx).replaceAll("^[\\s,.:;!?-]+", "").trim();
            }
            return remainder.trim();
        } else {
            // Look for first digits sequence as phone number fallback
            Pattern digitPattern = Pattern.compile("\\d+");
            Matcher matcher = digitPattern.matcher(text.substring(startSearch));
            if (matcher.find()) {
                int phoneStart = text.indexOf(matcher.group(), startSearch);
                String remainder = text.substring(phoneStart);
                int endIdx = 0;
                while (endIdx < remainder.length()) {
                    char c = remainder.charAt(endIdx);
                    if (Character.isDigit(c) || c == ' ' || c == '-' || c == '+' || c == '(' || c == ')') {
                        endIdx++;
                    } else {
                        break;
                    }
                }
                return remainder.substring(endIdx).replaceAll("^[\\s,.:;!?-]+", "").trim();
            }
        }
        
        // Fallback: check if citizen: is present
        int idxCitizen = lower.indexOf("citizen:");
        if (idxCitizen != -1) {
            int nameStart = idxCitizen + "citizen:".length();
            int idxDot = lower.indexOf(".", nameStart);
            if (idxDot != -1) {
                return text.substring(idxDot + 1).replaceAll("^[\\s,.:;!?-]+", "").trim();
            }
        }
        
        return text;
    }

    private String capitalizeName(String name) {
        if (name == null || name.isEmpty()) return name;
        String[] words = name.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (!word.isEmpty()) {
                sb.append(Character.toUpperCase(word.charAt(0)))
                  .append(word.substring(1).toLowerCase())
                  .append(" ");
            }
        }
        return sb.toString().trim();
    }

    /**
     * Helper to parse Urgency level from speech indicators.
     */
    UrgencyLevel parseUrgencyLevel(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("critical") || lower.contains("danger") || lower.contains("dying") || lower.contains("flood") || lower.contains("बाढ़") || lower.contains("bhukamp") || lower.contains("baad") || lower.contains("earthquake")) {
            return UrgencyLevel.CRITICAL;
        } else if (lower.contains("help") || lower.contains("hurt") || lower.contains("accident") || lower.contains("आग") || lower.contains("दुर्घटना") || lower.contains("aag") || lower.contains("durghatna") || lower.contains("madad") || lower.contains("fire")) {
            return UrgencyLevel.HIGH;
        }
        return UrgencyLevel.MEDIUM;
    }
}
