# ResqueGrid — Real-Time Spatial Emergency Dispatch System

[![ResqueGrid CI](https://github.com/MSACE/resquegrid/actions/workflows/ci.yml/badge.svg)](https://github.com/MSACE/resquegrid/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21%20Virtual%20Threads-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.0.6-brightgreen)
![PostGIS](https://img.shields.io/badge/PostgreSQL-PostGIS%203.3-336791)
![License: MIT](https://img.shields.io/badge/License-MIT-blue)

ResqueGrid is a high-concurrency **Emergency Dispatch & Spatial Coordination System** built with **Java 21 (Virtual Threads)**, **Spring Boot 4**, **PostgreSQL / PostGIS**, **Redis Geohash**, **RabbitMQ (with Dead-Letter Queueing)**, **WebSockets**, **Spring AI MCP Server**, and **Bhashini ULCA Multilingual Voice Triage**.

It captures distress calls via web UI, live microphone dictation, or telephony webhooks (English/Hindi/Hinglish), classifies the emergency category, dispatches the closest specialized rescue unit within its geodesic coverage radius, renders driving routes on an interactive Leaflet map (OpenStreetMap / Esri + OSRM), and synchronizes all operator dashboards in real time.

> See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for sequence diagrams, data models, and system design trade-offs.

---

## System Architecture

```mermaid
flowchart LR
    Citizen["Citizen / Operator<br/>(Web UI, Voice, Telephony)"] -->|REST / Web Speech| API["Spring Boot 4 REST API<br/>(Java 21 Virtual Threads)"]
    Telephony["Telephony Webhook<br/>(/api/v1/voice/callback)"] -->|Async Publish| RMQ["RabbitMQ Exchange & Queue<br/>(+ DLX / DLQ)"]
    RMQ --> Listener["VoiceQueueListener"]
    Listener -->|ASR & NMT| Trans["TranslationService<br/>(Bhashini ULCA + Fallback)"]
    Trans --> Match["MatchingService &<br/>IncidentClassificationService"]
    API --> Match
    Match -->|Geodesic ST_DWithin & <->| PostGIS[("PostgreSQL + PostGIS")]
    Match -->|GEOADD / GEOSEARCH| Redis[("Redis Geohash Cache")]
    Match -->|AUTO_DISPATCH / DELETE_DISTRESS| WS["WebSocket Hub (/ws/emergency)"]
    WS --> UI["Leaflet Map Console<br/>(OSM / Esri + OSRM Routing + Heatmap)"]
    AI["External LLM / Agent Clients"] <-->|Streamable MCP| MCP["Spring AI MCP Server<br/>(McpToolsConfig)"]
    MCP --> RMQ
    MCP --> Redis
```

---

## Key Engineering Highlights

1. **Specialized Dispatch with Smart Fallback (`IncidentClassificationService` + `MatchingService`)**
   - Automatically classifies emergency descriptions into `FIRE`, `MEDICAL`, `SECURITY`, `DISASTER`, or `GENERAL`.
   - Prioritizes matching unit types (`FIRE_ENGINE` for fire, `AMBULANCE` for medical, `POLICE` for security) within their patrol sector before gracefully falling back to the nearest general responder.
   - **Continuous Resolution Loop**: Resolving an incident (`POST /api/v1/emergency/responders/{id}/release`) removes the resolved request, syncs dashboards via `DELETE_DISTRESS`, and immediately redirects the freed unit to the next matching unassigned emergency in its sector.

2. **Hybrid Geospatial Indexing (PostGIS + Redis Geo)**
   - Uses PostGIS spatial `<->` K-NN operators for $O(\log N)$ nearest-neighbor ordering combined with `ST_DWithin(...::geography, ...)` for accurate WGS84 geodesic meter coverage checks.
   - Mirrors active unit coordinates in Redis (`GEOADD` / `GEOSEARCH`) via `RescueUnitTrackingService` with graceful fallback if Redis is unavailable.

3. **Java 21 Virtual Threads & Asynchronous Resilience**
   - Enabled globally via `spring.threads.virtual.enabled=true` plus dedicated virtual-thread executors in `EmergencyWebSocketHandler` for non-blocking socket broadcasts and `ResqueGridStressTester` for concurrency benchmarking.
   - Telephony and simulated voice payloads route through RabbitMQ (`resquegrid.voice.exchange`) with 60s TTL and Dead-Letter Queue (`resquegrid.voice.dlq`) protection via `AmqpRejectAndDontRequeueException`.

4. **Multilingual Voice Intake (Bhashini ULCA + NMT Fallback)**
   - `TranslationService` integrates with Bhashini's ULCA ASR + Translation pipeline (configured via environment variables) with Google Translate NMT and an offline deterministic Hindi/Hinglish emergency parser.

5. **Agentic Readiness via Spring AI MCP Server**
   - Exposes `@McpTool` endpoints (`simulateEmergencyCall`, `lookupNearbyRescueUnits`, `publishRescueUnitLocation`) using `spring-ai-starter-mcp-server-webmvc`.

6. **Validation, Centralized Exception Handling & Observability**
   - Jakarta Bean Validation (`@Valid`) and `GlobalExceptionHandler` (`@RestControllerAdvice`) return structured `ApiErrorResponse` JSON payloads.
   - Live metrics via `GET /api/v1/emergency/stats` and Spring Boot Actuator (`/actuator/health`).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Runtime** | Java 21 (Virtual Threads) |
| **Backend Framework** | Spring Boot 4.0.6, Spring Web, Validation, Actuator, WebSocket, WebFlux |
| **AI & Telephony** | Spring AI MCP Server (`2.0.0-M6`), Bhashini ULCA Pipeline, Web Speech API |
| **Spatial Database** | PostgreSQL 15 + PostGIS 3.3, Hibernate Spatial, JTS Core (`1.19.0`) |
| **Caching & Messaging** | Redis 7 (`GEOADD`/`GEOSEARCH`), RabbitMQ 3 (Direct Exchange + DLQ) |
| **Frontend Console** | Vanilla JS, Leaflet.js, OpenStreetMap & Esri Tiles, OSRM Routing, Leaflet.heat |
| **CI/CD & Testing** | GitHub Actions, Docker, Docker Compose, JUnit 5, Mockito |

---

## Quick Start

### Option 1: Docker Compose (Recommended)
Starts PostgreSQL+PostGIS, Redis, RabbitMQ, and the Spring Boot app together:

```bash
docker compose up --build
```

Then open:
- **Map Console:** `http://localhost:8081`
- **Health Check:** `http://localhost:8081/actuator/health`
- **RabbitMQ Management UI:** `http://localhost:15672` (`guest` / `guest`)

### Option 2: Run Locally with Maven
1. Copy `.env.example` to `.env` and ensure PostgreSQL (with `postgis` extension), Redis, and RabbitMQ are running locally.
2. Run the unit test suite:
   ```bash
   mvn clean test
   ```
3. Start the application:
   ```bash
   mvn spring-boot:run
   ```
4. Open `http://localhost:8081` and click **Load Sample Data** on the map toolbar to spawn specialized units and matched incidents.

---

## Key REST & WebSocket Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/v1/emergency/raise` | Register a distress request and trigger specialized auto-dispatch |
| `GET` | `/api/v1/emergency/all` | Fetch all active distress requests |
| `GET` | `/api/v1/emergency/nearby` | Spatial radius query (`latitude`, `longitude`, `radiusKm`) |
| `GET` | `/api/v1/emergency/stats` | Live incident counts, category breakdown, and unit utilization % |
| `POST` | `/api/v1/emergency/responders/register` | Register a rescue unit (`AMBULANCE`, `FIRE_ENGINE`, `POLICE`, `VOLUNTEER`) |
| `GET` | `/api/v1/emergency/responders/all` | List all registered rescue units |
| `GET` | `/api/v1/emergency/responders/nearest` | PostGIS K-NN nearest available responders |
| `POST` | `/api/v1/emergency/responders/{id}/assign` | Manually assign responder to a distress ID |
| `POST` | `/api/v1/emergency/responders/{id}/release` | Resolve active incident and auto-redirect unit to next pending request |
| `POST` | `/api/v1/voice/simulate` | Enqueue simulated multilingual voice emergency payload to RabbitMQ |
| `POST` | `/api/v1/voice/translate` | Translate Hindi emergency transcripts to English |
| `WS` | `/ws/emergency` | Real-time stream (`NEW_DISTRESS`, `AUTO_DISPATCH`, `DELETE_DISTRESS`, `NEW_RESPONDER`) |

---

## Concurrency Benchmark Utility

Run `com.resquegrid.backend.simulation.ResqueGridStressTester` against a live server to measure Virtual Thread throughput and P50/P90/P95/P99 latency percentiles:

```bash
mvn compile exec:java -Dexec.mainClass="com.resquegrid.backend.simulation.ResqueGridStressTester" -Dexec.args="http://localhost:8081/api/v1/emergency/raise 1000"
```

---

## Collaboration & License

- Contributions and Pull Requests are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) for our GitHub Flow branching, Conventional Commits, CI checks, and PR review guidelines.
- Licensed under the [MIT License](LICENSE).
