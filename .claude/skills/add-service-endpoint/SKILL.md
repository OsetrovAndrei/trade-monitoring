---
name: add-service-endpoint
description: Add a REST endpoint or WebSocket message to a Ktor service with its api-contract DTOs, bus events and tests.
---
1. DTOs first in `api-contract` (kotlinx-serialization, no Ktor/Android imports); extend `WsProtocolTest`-style serialization tests.
2. Route in the owning service, or in the hosted module that service registers (e.g. `server:history` in `service-core-api`, `server:instruments` in `service-market`; see the module map in `docs/roadmap.md`). Never call another service's code. Cross-service data goes through `EventBus` subjects or its HTTP API.
3. DB access only to the owning service's schema. A schema change is a Flyway migration in the module that owns the tables (a hosted module keeps its own migrations).
4. Content that carries a `ContentOrigin` (instruments, news): read the request's `showRussianContent` (default false) and filter on the server with `ContentPreferences.allows` from `core:model`.
5. Test with Ktor `testApplication` (see `CoreApiServiceTest`). Run `./gradlew -Ptm.skipAndroid=true :server:<service>:test :tools:architecture-tests:test`.
