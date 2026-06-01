package com.resquegrid.backend.model;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.resquegrid.backend.config.PointSerializer;
import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "responders")
public class Responder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "responder_type", nullable = false)
    private ResponderType responderType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ResponderStatus status;

    @Column(columnDefinition = "geometry(Point,4326)", nullable = false)
    @JsonSerialize(using = PointSerializer.class)
    private Point location;

    @Column(name = "coverage_radius_km", nullable = false)
    private Double coverageRadiusKm = 10.0; // Default 10km radius if unspecified

    @Column(name = "active_distress_id")
    private Long activeDistressId;

    // Constructors
    public Responder() {
    }

    public Responder(String name, ResponderType responderType, ResponderStatus status, Point location, Double coverageRadiusKm) {
        this.name = name;
        this.responderType = responderType;
        this.status = status;
        this.location = location;
        this.coverageRadiusKm = coverageRadiusKm != null ? coverageRadiusKm : 10.0;
        this.activeDistressId = null;
    }

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Point getLocation() {
        return location;
    }

    public void setLocation(Point location) {
        this.location = location;
    }

    public Double getCoverageRadiusKm() {
        return coverageRadiusKm;
    }

    public void setCoverageRadiusKm(Double coverageRadiusKm) {
        this.coverageRadiusKm = coverageRadiusKm != null ? coverageRadiusKm : 10.0;
    }

    public Long getActiveDistressId() {
        return activeDistressId;
    }

    public void setActiveDistressId(Long activeDistressId) {
        this.activeDistressId = activeDistressId;
    }
}
