package com.resquegrid.backend.dto;

import com.resquegrid.backend.model.ResponderStatus;
import com.resquegrid.backend.model.ResponderType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Data Transfer Object representing incoming Responder registration payload.
 */
public class ResponderDto {

    @NotBlank(message = "Responder call sign / name is required")
    private String name;

    @NotNull(message = "Responder type is required")
    private ResponderType responderType;

    @NotNull(message = "Responder status is required")
    private ResponderStatus status;

    @NotNull(message = "Latitude is required")
    @DecimalMin(value = "-90.0", message = "Latitude must be >= -90.0")
    @DecimalMax(value = "90.0", message = "Latitude must be <= 90.0")
    private Double latitude;

    @NotNull(message = "Longitude is required")
    @DecimalMin(value = "-180.0", message = "Longitude must be >= -180.0")
    @DecimalMax(value = "180.0", message = "Longitude must be <= 180.0")
    private Double longitude;

    @Positive(message = "Coverage radius must be positive")
    private Double coverageRadiusKm;

    private Long activeDistressId;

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
