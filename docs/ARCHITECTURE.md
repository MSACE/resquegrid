# ResqueGrid System Architecture

This document details ResqueGrid's end-to-end architecture, spatial indexing strategy, asynchronous telephony pipeline, and real-time dispatch lifecycle.

---

## 1. High-Level System Architecture

```mermaid
flowchart TB
    subgraph Clients["Client & Agent Interfaces"]
        UI["Dispatch Web Console<br/>(Leaflet + OSRM + Web Speech)"]
        Phone["Telephony Webhook<br/>(/api/v1/voice/callback)"]
        Agent["AI Agent Client<br/>(Streamable MCP)"]
    end

    subgraph App["Spring Boot 4 Backend (Java 21 Virtual Threads)"]
        API["REST Controllers<br/>(Emergency, Responder, Voice)"]
        Val["Bean Validation &<br/>GlobalExceptionHandler"]
        MCP["McpToolsConfig<br/>(@McpTool Server)"]
        Trans["TranslationService<br/>(Bhashini ULCA / NMT / Fallback)"]
        Class["IncidentClassificationService"]
        Match["MatchingService &<br/>ResponderService"]
        Alert["DynamicAlertService<br/>(@Async Virtual Threads)"]
        WS["EmergencyWebSocketHandler<br/>(/ws/emergency)"]
    end

    subgraph Infra["Persistence, Cache & Messaging"]
        RMQ["RabbitMQ<br/>(voice.exchange -> voice.queue -> DLQ)"]
        PostGIS[("PostgreSQL 15 + PostGIS 3.3<br/>SRID 4326 Geometry & ::geography")]
        Redis[("Redis 7<br/>GEOADD / GEOSEARCH")]
    end

    UI -->|REST JSON| API
    UI <-->|WebSocket Push| WS
    Phone -->|TwiML Form POST| API
    Agent <-->|MCP Protocol| MCP

    API --> Val
    API --> Trans
    API --> Match
    API -->|Enqueue Call| RMQ
    MCP -->|Simulate Call| RMQ
    MCP -->|Query / Update| Redis

    RMQ -->|VoiceQueueListener| Trans
    Trans --> Match
    Match --> Class
    Match <-->|K-NN <-> & ST_DWithin| PostGIS
    Match <-->|Sync Available Units| Redis
    Match --> Alert
    Match -->|AUTO_DISPATCH / NEW_DISTRESS / DELETE_DISTRESS| WS
```

---

## 2. Auto-Dispatch & Resolution Redirection Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Citizen
    participant Controller as EmergencyController
    participant Classifier as IncidentClassificationService
    participant Matcher as MatchingService
    participant DB as PostgreSQL / PostGIS
    participant Redis as Redis Geo Cache
    participant WS as WebSocket Hub
    actor Operator as Dispatch Console

    Citizen->>Controller: POST /api/v1/emergency/raise
    Controller->>Classifier: classify(description)
    Classifier-->>Controller: IncidentCategory (e.g. FIRE)
    Matcher->>DB: INSERT distress_requests (Point SRID 4326)
    Matcher->>DB: Find nearest AVAILABLE FIRE_ENGINE within coverage (ST_DWithin ::geography)
    alt Specialized unit found (or general fallback)
        Matcher->>DB: UPDATE responder -> status=BUSY, active_distress_id=id
        Matcher->>Redis: ZREM resquegrid:responders:locations unitId
        Matcher->>WS: Broadcast AUTO_DISPATCH (distress + responder)
        WS-->>Operator: Render OSRM street route + Dispatch Alert
    else No unit in range
        Matcher->>WS: Broadcast NEW_DISTRESS
        WS-->>Operator: Show unassigned incident card
    end

    Note over Operator,DB: Later, when Operator clicks "Resolve Incident"
    Operator->>Controller: POST /api/v1/emergency/responders/{id}/release
    Controller->>DB: DELETE resolved distress_request
    Controller->>WS: Broadcast DELETE_DISTRESS
    Controller->>DB: Release unit -> AVAILABLE, active_distress_id=null
    Controller->>Matcher: autoAssignReleasedResponder(id)
    Matcher->>DB: Query closest unassigned distress (category-first, then general)
    opt Pending distress found in patrol radius
        Matcher->>DB: Re-assign unit -> BUSY
        Matcher->>WS: Broadcast AUTO_DISPATCH (auto-redirection)
    end
```

---

## 3. Multilingual Voice Triage & DLQ Flow

```mermaid
flowchart LR
    Call["Inbound Call / Webhook<br/>(/api/v1/voice/callback or /simulate)"] --> Devanagari{"Contains Hindi<br/>Devanagari?"}
    Devanagari -- Yes --> Translate["TranslationService<br/>(Bhashini ULCA / NMT / Offline Fallback)"]
    Devanagari -- No --> Publish["RabbitTemplate.convertAndSend()"]
    Translate --> Publish
    Publish --> Exchange["resquegrid.voice.exchange<br/>(DirectExchange)"]
    Exchange --> MainQ["resquegrid.voice.queue<br/>(Durable, TTL=60s)"]
    MainQ --> Listener["VoiceQueueListener<br/>(@RabbitListener on Virtual Thread)"]
    Listener --> AudioCheck{"speechResult<br/>empty?"}
    AudioCheck -- Yes --> Bhashini["Bhashini ULCA ASR+NMT"]
    AudioCheck -- No --> Parse["Extract Name, Phone, Coordinates, Urgency"]
    Bhashini --> Parse
    Parse --> Persist["MatchingService.saveDistressRequest()"]
    Listener -.->|"Exception -> AmqpRejectAndDontRequeueException"| DLX["resquegrid.voice.dlx"]
    DLX --> DLQ["resquegrid.voice.dlq"]
```

---

## 4. Spatial Data Model

```mermaid
erDiagram
    DISTRESS_REQUESTS {
        bigint id PK
        varchar citizen_name
        varchar phone_number
        text description
        varchar urgency_level "CRITICAL | HIGH | MEDIUM | LOW"
        varchar incident_category "FIRE | MEDICAL | SECURITY | DISASTER | GENERAL"
        geometry location "Point SRID 4326 (lon, lat)"
    }

    RESPONDERS {
        bigint id PK
        varchar name
        varchar responder_type "AMBULANCE | FIRE_ENGINE | POLICE | VOLUNTEER"
        varchar status "AVAILABLE | BUSY | OFFLINE"
        double coverage_radius_km
        bigint active_distress_id FK "Nullable ref to active incident"
        varchar phone_number
        geometry location "Point SRID 4326 (lon, lat)"
    }

    RESPONDERS ||--o| DISTRESS_REQUESTS : "active_distress_id"
```

---

## 5. Key Design Decisions & Production Trade-Offs

| Area | Current Implementation | Production Scale Evolution |
| :--- | :--- | :--- |
| **Spatial Accuracy** | `<->` index operator for $O(\log N)$ ordering + `ST_DWithin(...::geography, meters)` for accurate WGS84 coverage checks | Add spatial GiST index migrations via Flyway/Liquibase |
| **Concurrency** | Java 21 Virtual Threads + Spring `@Transactional` boundaries | Add `SELECT ... FOR UPDATE SKIP LOCKED` on unit claims across horizontally scaled replicas |
| **Incident Lifecycle** | Active incidents deleted on resolution to keep active spatial table lean | Move resolved rows to an `incident_audit_log` table for SLA reporting |
| **WebSockets** | Direct in-memory `CopyOnWriteArraySet` sessions with virtual-thread fan-out | Add Redis Pub/Sub or STOMP broker relay for multi-node deployments |
| **Security** | Jakarta Bean Validation + `GlobalExceptionHandler` + restricted AMQP trusted packages | Add Spring Security + JWT/OAuth2 role-based auth (`DISPATCHER`, `RESPONDER`, `CITIZEN`) |
