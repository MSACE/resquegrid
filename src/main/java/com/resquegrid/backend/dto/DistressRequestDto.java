package com.resquegrid.backend.dto;

import com.resquegrid.backend.model.UrgencyLevel;

/**
 * Data Transfer Object for incoming Distress Registration request payloads.
 */
public class DistressRequestDto {

    private String name;
    private String phone;
    private String description;
    private UrgencyLevel urgency;
    private Double latitude;
    private Double longitude;

    // Default Constructor
    public DistressRequestDto() {
    }

    public DistressRequestDto(String name, String phone, String description, UrgencyLevel urgency, Double latitude, Double longitude) {
        this.name = name;
        this.phone = phone;
        this.description = description;
        this.urgency = urgency;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    // Getters and Setters
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public UrgencyLevel getUrgency() {
        return urgency;
    }

    public void setUrgency(UrgencyLevel urgency) {
        this.urgency = urgency;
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
}
