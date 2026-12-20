# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Bilboka ("car book") collects data about vehicles through a Facebook Messenger chat bot and exposes it through a small authenticated REST API. Kotlin + Spring Boot, Gradle multi-module. User-facing text, commit messages and many identifiers/comments are in Norwegian.

`README.md` documents the modules, environment variables and Heroku deployment. Update it when those change.

## Commands

Run from the root (`gradlew.bat` on Windows). Gradle needs JDK 17+ to run; the toolchain JDK is downloaded automatically.

- Build + all tests (what CI runs): `./gradlew build`
- Tests for one module: `./gradlew :bilboka-messagebot:test`
- Single test class / method: `./gradlew :bilboka-messagebot:test --tests "bilboka.messagebot.ServiceAdderTest"` (append `.methodName` or use wildcards)

## Architecture

- Dependencies point one way: `core` → `autosys-integration`; `messagebot` → `core`; `messenger-integration` → `messagebot`; `web` → `core` + `client`. `configuration` is the runnable application and ties them together; it also holds security config, Flyway migrations and cross-module integration tests.
- `core` exposes Exposed and the autosys DTOs as `api` dependencies because they appear in its signatures. Otherwise, each module declares the dependencies it uses itself.
- Every module applies `bilboka.plugin` from `buildSrc`, which adds common plugins and dependencies. Leave library versions to the Spring Boot BOM where possible; `buildSrc` comments explain where versions are set and how to override them.
- Spring's JSON handling is Jackson 3 (`tools.jackson.*`), but annotations are still `com.fasterxml.jackson.annotation.*`.

### Configuration properties

- Code never reads env vars directly. `application.yml` maps them to properties, bound to immutable `@ConfigurationProperties` classes.
- Each module enables its own through a `@Configuration` + `@EnableConfigurationProperties` class (e.g. `AutosysConfig`). Tests that list classes explicitly must include it.
- Required values are `@NotBlank` with an empty default in `application.yml` (`${ENV_VAR:}`), so a missing env var fails startup with a validation error instead of binding the literal `${...}`.
- Modules that component-scan `bilboka` in tests need values for all modules' required properties in their test `application.yml`.

### Database

- Persistence uses JetBrains Exposed 1.x in DAO style, not JPA. Packages are `org.jetbrains.exposed.v1.*`, and operators like `eq` must be imported (`org.jetbrains.exposed.v1.core.eq`).
- Public service methods in `core` open their own transaction (nested ones join the outer). Entity methods don't, so callers outside a service need an open `transaction { }`. Avoid calling external APIs while one is open (the chat bot's Autosys commands still do).
- When changing an Exposed table in `core`, add a Flyway migration in `bilboka-configuration/src/main/resources/db/migration/` (`V<major>_<minor>_<patch>__name.sql`).
- Tests don't use the migrated schema: each `H2Test` base class (`core`, `messagebot`, `web`, `configuration`) creates its tables with `SchemaUtils.create(...)`. Add new tables to those lists, and to the cleanup.

## Tests

JUnit + MockK/springmockk (`@MockkBean`, `@MockkSpyBean`). `*Test` is for unit tests with mocks, `*IT` for tests against H2.
