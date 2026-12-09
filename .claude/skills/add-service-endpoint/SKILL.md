---
name: add-service-endpoint
description: Add a REST endpoint or WebSocket message to a Ktor service with its api-contract DTOs, bus events and tests.
---
1. DTOs first in `api-contract` (kotlinx-serialization, no Ktor/Android imports); extend `WsProtocolTest`-style serialization tests.
2. Route in the owning service only; never call another service's code. Cross-service data goes through `EventBus` subjects or its HTTP API.
3. DB access only to the service's own schema; schema change as a Flyway migration in that service.
4. Apply `ContentPolicy` filtering for any content that carries an origin tag.
5. Test with Ktor `testApplication` (see `CoreApiServiceTest`). Run `./gradlew -Ptm.skipAndroid=true :server:<service>:test :tools:architecture-tests:test`.
