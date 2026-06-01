package com.resquegrid.backend.dto;

import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;

/**
 * Data Transfer Object representing incoming Responder registration payload.
 */
public class ResponderDto {

    private String name;
    private ResponderType responderType;
    private ResponderStatus status;
    private Double latitude;
    private Double longitude;
    private Double coverageRadiusKm;
    private Long activeDistressId;

    // Constructors
    public ResponderDto() {
    }

    public ResponderDto(String name, ResponderType responderType, ResponderStatus status, Double latitude, Double longitude, Double coverageRadiusKm) {
        this.name = name;
        this.responderType = responderType;
        this.status = status;
        this.latitude = latitude;
        this.longitude = longitude;
        this.coverageRadiusKm = coverageRadiusKm;
        this.activeDistressId = null;
    }

    public ResponderDto(String name, ResponderType responderType, ResponderStatus status, Double latitude, Double longitude, Double coverageRadiusKm, Long activeDistressId) {
        this.name = name;
        this.responderType = responderType;
        this.status = status;
        this.latitude = latitude;
        this.longitude = longitude;
        this.coverageRadiusKm = coverageRadiusKm;
        this.activeDistressId = activeDistressId;
    }

    // Getters and Setters
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ResponderType getResponderType() {
        return responderType;
    }

    public void setResponderType(ResponderType responderType) {
        this.responderType = responderType;
    }

    public ResponderStatus getStatus() {
        return status;
    }

    public void setStatus(ResponderStatus status) {
        this.status = status;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public Double getCoverageRadiusKm() {
        return coverageRadiusKm;
    }

    public void setCoverageRadiusKm(Double coverageRadiusKm) {
        this.coverageRadiusKm = coverageRadiusKm;
    }

    public Long getActiveDistressId() {
        return activeDistressId;
    }

    public void setActiveDistressId(Long activeDistressId) {
        this.activeDistressId = activeDistressId;
    }
}
