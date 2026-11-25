# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

Bilboka ("car book") collects data about vehicles (fuel, maintenance, service, PKK/EU-kontroll, trips) through a Facebook Messenger chat bot, and exposes the data through a small authenticated REST API. Kotlin + Spring Boot 2.6, JDK 17, Gradle multi-module. User-facing text, commit messages and many identifiers/comments are in Norwegian.

## Commands

Use the root Gradle wrapper (`./gradlew`, or `gradlew.bat` on Windows). Each module also contains its own (outdated) wrapper; ignore those, builds are driven from the root. The build needs JDK 17. If the default `java` is older, set `JAVA_HOME` to a JDK 17 (e.g. `~/.jdks/corretto-17.0.6`).

- Build + all tests (what CI runs): `./gradlew build`
- Tests for one module: `./gradlew :bilboka-messagebot:test`
- Single test class / method: `./gradlew :bilboka-messagebot:test --tests "bilboka.messagebot.ServiceAdderTest"` (append `.methodName` or use wildcards)
- Heroku build: `./gradlew stage` (shadowJar; `Procfile` runs `bilboka-configuration/build/libs/bilboka-configuration-0.0.1-SNAPSHOT-all.jar`)

Running the app requires env vars: `DATABASE_URL` (Postgres URI, parsed in `BilbokaApplication.kt`), `PORT`, `MESSENGER_*`, `AKF_DATAUTLEVERING_URL`, `AUTOSYS_APIKEY`, `WEB_PRIVATE_KEY` (see `bilboka-configuration/src/main/resources/application.properties`).

## Module architecture

Dependency direction (bottom → top):

- `bilboka-autosys-integration` — OkHttp client for Statens vegvesen's Autosys/AKF vehicle data API.
- `bilboka-core` — domain + persistence. Uses **JetBrains Exposed 1.x** (packages `org.jetbrains.exposed.v1.*`; DAO style: `object XxxTable : IntIdTable` + `class Xxx : IntEntity`), not JPA. Query operators like `eq` must be imported (`org.jetbrains.exposed.v1.core.eq`). Key services: `Book` (book entries: fuel, maintenance, service, events), `VehicleService`, `UserService`, `TripService`, fuel estimation, and PDF report generation (Thymeleaf template `report_template.html` → flying-saucer PDF).
- `bilboka-messagebot` — transport-agnostic chat bot. Depends on core.
- `bilboka-messenger-integration` — Facebook Messenger webhook (`/webhook`, signature-verified), Send/Profile API consumers, and the `BotMessenger` implementation. Depends on messagebot.
- `bilboka-client` — DTOs shared with API consumers.
- `bilboka-web` — REST resources (`/vehicles/**` etc.). Depends on core + client.
- `bilboka-configuration` — the Spring Boot application (`bilboka.BilbokaApplicationKt`), security config (API-key/encoded-email auth filter), Flyway migrations, and cross-module integration tests. Only this module produces a runnable jar; others have `bootJar` disabled.

`buildSrc` defines the `bilboka.plugin` Gradle plugin applied by every module (Spring Boot, Kotlin Spring, dependency-management plugins, and common deps like Spring Boot starter, JUnit, logback). Shared versions live in `buildSrc/src/main/kotlin/bilboka/dependencies/Dependencies.kt`.

Spring Boot is deliberately held at 2.6.3. The Spring dependency-management plugin forces Boot BOM versions onto transitive dependencies, so upgrading a BOM-managed library (JUnit, OkHttp, H2, Flyway) requires overriding its BOM property in `BilbokaPlugin.kt`. A version in a `platform(...)` or on a single artifact is not enough. Constraints while on Boot 2.6: Gradle must stay on 8.x, Shadow on 8.3.x, Flyway on 8.5.x, and flying-saucer on 9.x (10.x needs Java 21; runtime is Java 17 per `system.properties`).

### Database

- Schema is managed by Flyway migrations in `bilboka-configuration/src/main/resources/db/migration/` (`V<major>_<minor>_<patch>__name.sql`). When changing an Exposed table in core, add a new migration there.
- Exposed connects directly via `Database.connect` in `main()`, not through a Spring `DataSource`.
- Tests in `bilboka-configuration` start the Spring context, which runs the Flyway migrations against an embedded H2 database (not the one Exposed uses).
- Tests use in-memory H2 via per-module `H2Test` base classes that call `SchemaUtils.create(...)` with an explicit table list. New tables must be added to those lists (core, messagebot, web, configuration each have their own `H2Test`).

### Chat bot flow (messagebot)

- `MessageBot.processMessage` finds/creates a `Conversation` (kept in-memory per `sourceID-senderID`), rejects duplicate messages within 10 s, then runs commands inside a serializable Exposed `transaction`.
- Commands are registered explicitly in `MessageBot.commandRegistry` — a new command must be added there. Each extends `ChatCommand` via either `CarBookCommand` (requires a registered user) or `GeneralChatCommand` (anyone), and implements `isMatch` (usually a regex, see `RegexCheatSheet.kt` for shared patterns like `VEHICLE_REGEX`, `ODOMETER_REGEX`) and `execute`.
- Multi-step dialogs: a command calls `conversation.claim(this, state)` to capture the next message; the claiming command receives it regardless of matching, and retrieves its state with `withdrawClaim<State>(this)`. `DataCollectingChatState`/`QueryableDataItem`/`askForNext` support asking for several values in sequence (answers like "ukjent"/"vet ikke" mark optional items unknown).
- Commands implementing `Undoable<T>` call `conversation.setUndoable(...)` so the "angre" command (`UndoLast`) can revert the last action.
- Exceptions map to user replies: `ImpossibleChatActionException`, `ImpossibleBilbokaActionException` (core), `VehicleNotFoundException`.

### Tests

JUnit + MockK and springmockk (3.x is the last line for Boot 2). Naming convention: `*Test` for unit tests with mocks (e.g. messagebot tests extend `AbstractMessageBotTest`), `*IT` for tests against H2.
