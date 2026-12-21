# Bilboka!

Samler data om bilen via messenger-chat: drivstoff, vedlikehold, service, EU-kontroll og turer. Dataene er også
tilgjengelige gjennom et lite REST-API.

Skriv `hjelp` til boten for å se de vanligste kommandoene.

## Moduler

| Modul | Innhold |
| --- | --- |
| `bilboka-autosys-integration` | Klient for kjøretøydata fra Statens vegvesen (Autosys) |
| `bilboka-giphy-integration` | Klient for tilfeldige gif-er fra Giphy |
| `bilboka-core` | Domene, database og PDF-rapporter |
| `bilboka-messagebot` | Chatboten, uavhengig av meldingskanal |
| `bilboka-messenger-integration` | Kobler chatboten til Facebook Messenger (`/webhook`) |
| `bilboka-client` | DTO-er som deles med brukere av API-et |
| `bilboka-web` | REST-API (`/vehicles`) |
| `bilboka-configuration` | Selve Spring Boot-applikasjonen, med sikkerhet, konfigurasjon og databasemigreringer |

## Bygge og teste

Krever JDK 17 eller nyere for å kjøre Gradle. JDK-en som koden kompileres med, lastes ned automatisk ved behov.

```shell
./gradlew build                     # Bygg og kjør alle tester
./gradlew :bilboka-messagebot:test  # Test én modul
```

Testene bruker H2 i minnet og trenger ingen database.

## Konfigurasjon

Applikasjonen trenger en PostgreSQL-database og konfigureres med miljøvariabler. Databaseskjemaet opprettes og
oppdateres av Flyway ved oppstart.

| Variabel | Påkrevd | Beskrivelse |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | Ja | JDBC-URL til databasen |
| `SPRING_DATASOURCE_USERNAME` | Ja | Databasebruker |
| `SPRING_DATASOURCE_PASSWORD` | Ja | Databasepassord |
| `MESSENGER_VERIFY_TOKEN` | Ja | Token for verifisering av webhooken |
| `MESSENGER_PAGE_ACCESS_TOKEN` | Ja | Tilgangstoken for Facebook-siden |
| `MESSENGER_SEND_URL` | Ja | URL til Messengers Send API |
| `MESSENGER_PROFILE_URL` | Ja | URL til Messengers Profile API |
| `MESSENGER_APP_SECRET` | Ja | App-hemmelighet, brukes til å verifisere signaturen på innkommende meldinger |
| `AKF_DATAUTLEVERING_URL` | Ja | URL til Statens vegvesens datautlevering |
| `AUTOSYS_APIKEY` | Ja | API-nøkkel til Statens vegvesen |
| `AUTOSYS_TIMEOUT` | Nei | Hvor lenge et oppslag hos Statens vegvesen kan ta, f.eks. `10s` (standard `5s`) |
| `GIPHY_API_KEY` | Nei | API-nøkkel til Giphy, for `random gif`. Uten den svarer boten at gif-er ikke er satt opp |
| `WEB_API_ENABLED` | Nei | Skrur på innlogging med API-nøkkel (standard `false`). Når den er av, gir beskyttede stier 401 |
| `WEB_PRIVATE_KEY` | Når `WEB_API_ENABLED=true` | Privat RSA-nøkkel (PKCS#8) som dekrypterer API-nøklene |
| `PORT` | Nei | Standard `8080` |

## Kjøre på Heroku

Heroku bygger med `./gradlew stage` og starter jar-en som er angitt i `Procfile`. Heroku setter `PORT`, og
`SPRING_DATASOURCE_*` settes ut fra `DATABASE_URL`. De andre variablene må settes manuelt.
