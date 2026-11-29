# Changelog

All notable changes to **ResqueGrid** are documented in this file following [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Conventional Commits](https://www.conventionalcommits.org/).

## [1.0.0] - 2026-11-29

### Added
- **Specialized Emergency Dispatch (`IncidentClassificationService`, `MatchingService`)**: Semantic keyword classification (`FIRE`, `MEDICAL`, `SECURITY`, `DISASTER`, `GENERAL`) with category-matched responder lookup and general nearest-unit fallback.
- **Geodesic Spatial Queries (`ResponderRepository`, `DistressRequestRepository`)**: PostGIS `<->` index ordering paired with `ST_DWithin(...::geography, meters)` coverage validation.
- **Hybrid Redis Tracking (`RescueUnitTrackingService`)**: Real-time `GEOADD`/`GEOSEARCH` sync on responder registration, assignment, and release.
- **Multilingual Voice Pipeline (`TranslationService`, `VoiceQueueListener`, `RabbitMQConfig`)**: Bhashini ULCA integration, NMT fallback, offline Hindi emergency parser, and RabbitMQ Dead-Letter Queue (`resquegrid.voice.dlq`) protection.
- **Spring AI MCP Server (`McpToolsConfig`)**: Exposes `simulateEmergencyCall`, `lookupNearbyRescueUnits`, and `publishRescueUnitLocation` as `@McpTool` endpoints.
- **Validation & Observability**: Jakarta Bean Validation, centralized `GlobalExceptionHandler` (`ApiErrorResponse`), `/api/v1/emergency/stats`, and Spring Boot Actuator (`/actuator/health`).
- **Interactive Map Console (`index.html`)**: OpenStreetMap and Esri basemap layers, OSRM street routing, urgency density heatmap, coverage radius overlays, voice dictation, and live WebSocket synchronization.
- **GitHub Engineering Workflow**: GitHub Actions CI (`.github/workflows/ci.yml`), PR/Issue templates, `CODEOWNERS`, `CONTRIBUTING.md`, `docs/ARCHITECTURE.md`, and 31 JUnit 5 + Mockito unit tests.
