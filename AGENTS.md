# AGENTS.md

Guide for AI agents working in this repo. It is listed in `.git/info/exclude`: keep it up to date, never commit it.

## What this is

Backend for Custiva's market and educational hub (Egypt). Sellers register, then will sell products, classes and vouchers/offers. Screens arrive in batches from the user. Built so far: seller sign-in and registration, review, signing and activation through A14.

- Stack: Spring Boot 4.2, Java 25, SQLite, Flyway, Maven wrapper. Base package `com.custiva.hub`.
- Contract: `docs/api/openapi.yaml` is the source of truth. `docs/api/README.md` maps screens to endpoints and lists open questions with the assumption made for each.

## Commands

```sh
./mvnw verify                                  # build + all tests
./mvnw test -Dtest=SellerOnboardingTest        # one class
./mvnw spring-boot:run                         # local profile; sign in with email/password
npx @redocly/cli lint docs/api/openapi.yaml --extends=recommended
```

## Modules (bounded contexts)

| Module | Owns | May use |
|---|---|---|
| `identity` | Accounts, OTP challenges, Google and (local) password sign-in, tokens | `legal`, `onboarding` |
| `onboarding` | Registration, encrypted evidence storage and review history | `catalog`, `locations`, `legal` |
| `legal` | Document versions, who accepted which terms | - |
| `catalog` | Option lists for multi-selects and dropdowns | - |
| `locations` | Countries, governorates, cities | - |
| `shared` | `SellerId`, domain exceptions, web and security setup | - |

A module's root package is its public API. Everything in its subpackages is private to it.

Layers inside a module:

- `domain`: aggregates, value objects, repository interfaces. Plain Java only: no Spring, JPA or Jackson.
- `application`: use cases and transactions, and ports for outside services.
- `infrastructure`: JPA/JDBC, crypto, providers.
- `web`: controllers and request/response records.

`ArchitectureTest` enforces all of this. If it fails, fix the design; do not loosen the rule.

Read-only reference modules (`catalog`, `locations`, `legal`) have no domain layer on purpose: an interface, a `JdbcClient` class and a controller. Give a module a domain layer when it has rules to protect.

## Conventions

- Rules live in aggregates. Services load, call one aggregate method, save. They also do checks that need another module, such as whether a catalog code exists.
- Aggregates are separate from JPA entities. Entities only copy state (`copyFrom` / `toDomain`).
- JPA for aggregates, `JdbcClient` for reference data and logs.
- Reference another aggregate by id. No foreign keys between modules.
- Errors: throw a `shared.domain` exception with a stable code. `ApiExceptionHandler` produces the problem+json. Invalid input is 422, not 400.
- Enums are lower snake case in JSON and upper case in Java and the database.
- Take time from the injected `Clock`, never `Instant.now()`. It ticks in milliseconds because SQLite JDBC rounds finer times, which breaks exact comparisons.
- Controllers get `/v1` automatically; do not write it in mappings.
- Endpoints need a token unless listed in `SecurityConfig`.
- Schema changes are new Flyway files. Never edit a migration that has been merged.
- `db/local` holds local-only seed data.

## Adding a new batch of screens

1. Read every image, including the yellow annotation boxes. Skip screens marked "Do not build".
2. Update `openapi.yaml`, the screen map and the open questions. Record every assumption there.
3. Decide which module owns it. New language or lifecycle usually means a new module: vouchers will not belong in `onboarding`.
4. Write the domain and its unit tests, then application, infrastructure with a migration, and web.
5. Extend `SellerJourneyTest` or add a journey test with `@ApiTest`.
6. Run `./mvnw verify`. `ContractTest` fails when paths or methods differ from the contract. It does not compare schemas, so check those yourself.

## Checking a running app

Use a temporary CUSTIVA_DB_PATH and a free port for smoke tests. Never remove the Docker volumes. Use one API instance with one pooled connection for SQLite.

## Swagger UI

`/swagger-ui.html`, `local` profile only (`SwaggerUiConfig`). Maven copies `docs/api/openapi.yaml` onto the classpath and the page renders it. Do not add springdoc: a spec generated from code would be a second source of truth. After editing the contract, restart the app to see the change.

## Traps

- `OtpService.verify` and `SessionService.refresh` use `noRollbackFor`: a wrong code must cost a try, and a replayed refresh token must end the session, even though both throw.
- Two wrong tries per code and the per-phone send limit together prevent code guessing. Do not relax one alone.
- Phone sign-in must not reveal whether an account exists until the code is correct.
- `LocalAuthController` and `LocalOtpSender` are `local` only. Never enable them elsewhere: `GET /auth/otp/codes/{phone}` lets anyone sign in as any phone, and password sign-in has no email verification, reset or limit on guesses.
- Password, Google and phone accounts are separate; nothing links them. Password and Google accounts accept terms with the personal details.
- Spring Data ignores repository interfaces nested in a class. Keep them in their own files.
- Spring Modulith was left out because only a milestone supported Boot 4.2 in December 2026. ArchUnit does that job.

## Not done yet

- SMS/voice provider (`OtpSender`) and real legal texts. Both block deployment.
- Keep draft legal documents and Operator access local. Contract signing is independent of deal permissions.
- Configure CUSTIVA_MAPS_URL for live map lookup. Use the README for private evidence storage settings.
- Full lists for job titles (six demo choices) and cities (a starter list).
- Arabic labels. Rate limits per IP address. Cleanup of old `otp_*` and `refresh_token` rows.

## Git

Work on feature branches. Commit and push only when the user asks.
