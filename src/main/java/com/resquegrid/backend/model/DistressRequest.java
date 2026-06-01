package com.resquegrid.backend.model;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.resquegrid.backend.config.PointSerializer;
import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "distress_requests")
public class DistressRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "citizen_name", nullable = false)
    private String citizenName;

    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "urgency_level", nullable = false)
    private UrgencyLevel urgencyLevel;

    @Column(columnDefinition = "geometry(Point,4326)", nullable = false)
    @JsonSerialize(using = PointSerializer.class)
    private Point location;

    // Constructors
    public DistressRequest() {
    }

    public DistressRequest(String citizenName, String phoneNumber, String description, UrgencyLevel urgencyLevel, Point location) {
        this.citizenName = citizenName;
        this.phoneNumber = phoneNumber;
        this.description = description;
        this.urgencyLevel = urgencyLevel;
        this.location = location;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCitizenName() {
        return citizenName;
    }

    public void setCitizenName(String citizenName) {
        this.citizenName = citizenName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public UrgencyLevel getUrgencyLevel() {
        return urgencyLevel;
    }

    public void setUrgencyLevel(UrgencyLevel urgencyLevel) {
        this.urgencyLevel = urgencyLevel;
    }

    public Point getLocation() {
        return location;
    }

    public void setLocation(Point location) {
        this.location = location;
    }
}
