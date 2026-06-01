package com.resquegrid.backend.dto;

/**
 * Event wrapper for WebSocket broadcasts.
 */
public class WebSocketEvent {

    private String eventType;
    private Object data;

    // Constructors
    public WebSocketEvent() {
    }

    public WebSocketEvent(String eventType, Object data) {
        this.eventType = eventType;
        this.data = data;
    }

    // Getters and Setters
    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
