# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Overview

Bilboka ("car book") collects data about vehicles (fuel, maintenance, service, PKK/EU-kontroll, trips) through a Facebook Messenger chat bot, and exposes the data through a small authenticated REST API. Kotlin + Spring Boot 4.2, Java 25, Gradle 9 multi-module. User-facing text, commit messages and many identifiers/comments are in Norwegian.

## Commands

Use the root Gradle wrapper (`./gradlew`, or `gradlew.bat` on Windows); builds are driven from the root. Gradle itself needs JDK 17+ to run (if the default `java` is older, set `JAVA_HOME`, e.g. `~/.jdks/corretto-17.0.6`). Compilation and tests use a Java 25 toolchain, which Gradle downloads automatically (foojay resolver in `settings.gradle.kts`) if it isn't installed.

The Java version is set in `Versions.java` (`buildSrc/.../dependencies/Dependencies.kt`) and applied to all projects as a toolchain in the root `build.gradle.kts`. When changing it, also update `system.properties` (Heroku runtime, and the JDK Heroku runs Gradle on, so the Gradle version must support it) and the JDK in `.github/workflows/build.yml`.

- Build + all tests (what CI runs): `./gradlew build`
- Tests for one module: `./gradlew :bilboka-messagebot:test`
- Single test class / method: `./gradlew :bilboka-messagebot:test --tests "bilboka.messagebot.ServiceAdderTest"` (append `.methodName` or use wildcards)
- Heroku build: `./gradlew stage` (Spring Boot `bootJar` of `bilboka-configuration`; `Procfile` runs `bilboka-configuration/build/libs/bilboka-configuration-0.0.1-SNAPSHOT.jar`). Don't reintroduce Shadow: Boot 4 spreads auto-configuration over many jars whose `META-INF/spring/*.imports` files a shadow jar would clobber.

Running the app requires env vars: `SPRING_DATASOURCE_URL`/`_USERNAME`/`_PASSWORD` (set on Heroku by the JVM buildpack from `DATABASE_URL`), `MESSENGER_*`, `AKF_DATAUTLEVERING_URL`, `AUTOSYS_APIKEY`; optionally `PORT` (default 8080). The REST API's key authentication is off unless `WEB_API_ENABLED=true`, which also requires `WEB_PRIVATE_KEY`; while off, `AuthenticationFilter`/`EncodedEmailKeyAuthService` aren't created and protected paths return 401. They are mapped in `bilboka-configuration/src/main/resources/application.yml`.

### Configuration

Code never reads env vars directly; `application.yml` maps them to properties, which are bound to immutable `@ConfigurationProperties` classes (`MessengerProperties`, `AutosysProperties`, `WebProperties`). Each module enables its own via a `@Configuration` + `@EnableConfigurationProperties` class (e.g. `AutosysConfig`), so tests listing classes explicitly must include that config class. Required values are `@NotBlank` and get an empty default in `application.yml` (`${ENV_VAR:}`), so a missing env var fails startup with a validation error instead of binding the literal `${...}`. In YAML, quote values like `"no"` that would otherwise parse as booleans. Modules that component-scan `bilboka` in tests need test values for all modules' required properties in their test `application.yml`.

## Module architecture

Dependency direction (bottom → top):

- `bilboka-autosys-integration` — OkHttp client for Statens vegvesen's Autosys/AKF vehicle data API.
- `bilboka-core` — domain + persistence. Exposes Exposed and the autosys DTOs as `api` dependencies, since its entities and services use those types in their signatures; other modules must declare the dependencies they use themselves (no transitive leakage of `implementation` deps). Uses **JetBrains Exposed 1.x** (packages `org.jetbrains.exposed.v1.*`; DAO style: `object XxxTable : IntIdTable` + `class Xxx : IntEntity`), not JPA. Query operators like `eq` must be imported (`org.jetbrains.exposed.v1.core.eq`). Key services: `Book` (book entries: fuel, maintenance, service, events), `VehicleService`, `UserService`, `TripService`, fuel estimation, and PDF report generation (Thymeleaf template `report_template.html` → flying-saucer PDF).
- `bilboka-messagebot` — transport-agnostic chat bot. Depends on core.
- `bilboka-messenger-integration` — Facebook Messenger webhook (`/webhook`, signature-verified), Send/Profile API consumers, and the `BotMessenger` implementation. Depends on messagebot.
- `bilboka-client` — DTOs shared with API consumers.
- `bilboka-web` — REST resources (`/vehicles/**` etc.). Depends on core + client.
- `bilboka-configuration` — the Spring Boot application (`bilboka.BilbokaApplicationKt`), security config (API-key/encoded-email auth filter), Flyway migrations, and cross-module integration tests. Only this module produces a runnable jar; others have `bootJar` disabled.

`buildSrc` defines the `bilboka.plugin` Gradle plugin applied by every module (Spring Boot, Kotlin Spring, dependency-management plugins, and common deps like Spring Boot starter, JUnit, logback). Shared versions live in `buildSrc/src/main/kotlin/bilboka/dependencies/Dependencies.kt`.

The Spring Boot version is set in exactly one place: the `spring-boot-gradle-plugin` dependency in `buildSrc/build.gradle.kts`. The BOM coordinates (`Libs.springbootDependencies`) are derived from it via `SpringBootPlugin.BOM_COORDINATES`. Prefer leaving library versions to the Boot BOM (JUnit, H2, Flyway, Postgres driver, Jackson). The dependency-management plugin forces BOM versions onto transitive dependencies, so overriding a BOM-managed library needs its BOM property set (e.g. `project.extensions.extraProperties["h2.version"]` in `BilbokaPlugin.kt`), not just a version on the artifact. OkHttp is not managed by Boot 4 and comes from its own BOM (`Libs.okHttp`).
Boot 4 specifics worth knowing:
- Starters are modular: `spring-boot-starter-webmvc` (not `-web`), `spring-boot-starter-flyway` (plain `flyway-core` no longer triggers auto-configuration) plus `flyway-database-postgresql`, and test starters like `spring-boot-starter-webmvc-test` / `spring-boot-starter-security-test`. Test slice annotations live in e.g. `org.springframework.boot.webmvc.test.autoconfigure`.
- Spring's own JSON handling is Jackson 3 (`tools.jackson.*`, Kotlin module `tools.jackson.module:jackson-module-kotlin`). Annotations are still `com.fasterxml.jackson.annotation.*`.
- `SecurityConfig` uses `authorizeHttpRequests`, which also guards error dispatches, so `/error` must stay in the `permitAll` list or `sendError(400)` from filters turns into 401. Spring path patterns don't allow `**` in the middle of a pattern, so list sample endpoints explicitly.

### Database

- Schema is managed by Flyway migrations in `bilboka-configuration/src/main/resources/db/migration/` (`V<major>_<minor>_<patch>__name.sql`). When changing an Exposed table in core, add a new migration there.
- Exposed connects to Spring's `DataSource` (the one Flyway migrates) in `DatabaseConfig`, and sets it as Exposed's default database.
- Tests in `bilboka-configuration` start the Spring context, which runs the Flyway migrations against an embedded H2 database. Their `H2Test` then makes its own H2 database Exposed's default, so the tests use that one.
- Tests use in-memory H2 via per-module `H2Test` base classes that call `SchemaUtils.create(...)` with an explicit table list. New tables must be added to those lists (core, messagebot, web, configuration each have their own `H2Test`).

### Chat bot flow (messagebot)

- `MessageBot.processMessage` finds/creates a `Conversation` (kept in-memory per `sourceID-senderID`), rejects duplicate messages within 10 s, then runs commands inside a serializable Exposed `transaction`.
- Commands are registered explicitly in `MessageBot.commandRegistry` — a new command must be added there. Each extends `ChatCommand` via either `CarBookCommand` (requires a registered user) or `GeneralChatCommand` (anyone), and implements `isMatch` (usually a regex, see `RegexCheatSheet.kt` for shared patterns like `VEHICLE_REGEX`, `ODOMETER_REGEX`) and `execute`.
- Multi-step dialogs: a command calls `conversation.claim(this, state)` to capture the next message; the claiming command receives it regardless of matching, and retrieves its state with `withdrawClaim<State>(this)`. `DataCollectingChatState`/`QueryableDataItem`/`askForNext` support asking for several values in sequence (answers like "ukjent"/"vet ikke" mark optional items unknown).
- Commands implementing `Undoable<T>` call `conversation.setUndoable(...)` so the "angre" command (`UndoLast`) can revert the last action.
- Exceptions map to user replies: `ImpossibleChatActionException`, `ImpossibleBilbokaActionException` (core), `VehicleNotFoundException`.

### Tests

JUnit 6 + MockK and springmockk 5.x (`@MockkBean`, `@MockkSpyBean`; the old `@SpykBean` is gone). Naming convention: `*Test` for unit tests with mocks (e.g. messagebot tests extend `AbstractMessageBotTest`), `*IT` for tests against H2.
