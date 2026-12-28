# market-and-educational-hub-web

Backend for Custiva's market and educational hub. Spring Boot 4.2, Java 25, SQLite.

## Seed data

A new SQLite database starts with one Flyway migration, including catalog options, Egypt, its governorates and starter cities. Files created with the previous migration history need a fresh database path or a separate data transfer. Keep the original file and backups.

For a local demo, sign in with phone `+201000000099` and code `1234`. Demo Yarn Shop resumes at personal details. Restarting preserves edits. Docker excludes this seller and the draft legal documents.

## Run locally

Needs JDK 25. For Docker deployment, follow the [Compose guide](deploy/README.md).

```sh
./mvnw spring-boot:run
```

This uses the `local` profile: it opens `custiva.sqlite`, applies the migrations, and needs no Google or SMS setup. Sign in with email and password, or use the phone flow and use fixed code `1234` locally. You can also read it from `GET /v1/auth/otp/codes/{phone}` (also in the log). Code lookup exists only locally. See [private mobile development](deploy/README.md) for shared testing. The API is at `http://localhost:8080/v1`.

Open the [local HTML client](http://127.0.0.1:8080/swagger/client.html) to walk through the API. Use synthetic accounts and the two sample image buttons. Switch between Seller and Operator in the same tab. Open **API requests** to inspect responses. Refresh inside the client to check a decision. Reloading the browser clears the in-memory sessions, and signing back in resumes the saved application.

For the full flow, configure evidence storage and the Operator password as described below. If you saved a demo password in `~/.config/custiva/local-operator.txt`, export `CUSTIVA_OPERATOR_PASSWORD="$(cat ~/.config/custiva/local-operator.txt)"` before starting the server. Keep the demo bound to loopback with `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.address=127.0.0.1`.

Swagger UI is at `http://localhost:8080/swagger-ui.html`, in the `local` and `mobile-dev` profiles. To call protected endpoints:

1. `POST /auth/password/sign-up` with an email and a password of 8+ characters.
2. Copy `tokens.accessToken` from the response and paste it into **Authorize**.

```sh
./mvnw verify   # build and all tests using isolated SQLite databases
```

## Seller registration, review and signing

See the [screen map](docs/api/README.md) for draft resume, ID uploads, confirmation and status. The review service stores each submission and decision as a separate version in SQLite. The authenticated seller sees only their own application. Staff grants come from the server.

For the local demo, set `CUSTIVA_OPERATOR_PASSWORD` to a separate random password of at least 16 characters before starting the server. POST to `/v1/auth/operator` with a JSON password. Use that session for the [review queue and decisions](docs/api/README.md). Set `CUSTIVA_OPERATOR_EVIDENCE=false` to test a reviewer who cannot open images. Staff login and review routes are disabled outside local. The local message stub records a prompt after commit. It sends no SMS.

ID uploads require a private directory and encryption key. Without them uploads return 503. Use synthetic fixtures only. For a local shell, create a private key once and reuse it across restarts.

```sh
umask 077
mkdir -p "$HOME/.config/custiva"
keyfile="$HOME/.config/custiva/local-evidence.key"
if [ ! -f "$keyfile" ]; then openssl rand -base64 32 > "$keyfile"; fi
export CUSTIVA_EVIDENCE_KEY="$(cat "$keyfile")"
export CUSTIVA_EVIDENCE_DIRECTORY="$HOME/.local/share/custiva/evidence"
./mvnw spring-boot:run
```

Set `CUSTIVA_MAPS_URL` to the approved geocoder base URL for A09. Without it, address lookup returns 503 and manual pins still work. ID images default to 5 MiB each under `CUSTIVA_ID_IMAGE_LIMIT`. Paper attachments accept PDF, JPEG or PNG up to 10 MB. The servlet accepts up to 10 MiB per file and 11 MiB including headers.

| Setting | Value |
|---|---|
| `CUSTIVA_EVIDENCE_DIRECTORY` | Private POSIX directory outside the repository and web root |
| `CUSTIVA_EVIDENCE_KEY` | Base64 encoding of 32 random bytes, stored separately from files and authentication secrets |
| `CUSTIVA_EVIDENCE_KEY_VERSION` | Positive integer, defaults to 1 |

The store uses one active key. Keep it stable across restarts. Replacing it makes previous files unreadable without the old key. Before using real documents, settle retention and key rotation. The server validates the actual image and binds both references to the authenticated seller. Never pass a caller-supplied file reference directly to the store.

## Signing and home

The local profile uses a [blank demo agreement](src/main/resources/agreements/local-draft.pdf). Download, print, sign and upload a copy with synthetic details. The [signing flow](docs/api/README.md) returns receipts as JSON. Configure `custiva.agreement-pdf` with an approved PDF resource for other environments. Without a file, downloads return 503.

Use `CUSTIVA_OPERATOR_PAPER_CHECKS=false` to remove signature review permission. Paper signing requires encrypted storage. The app shows a 24-hour review target. Approval activates the seller if consent is current. A returned copy can be replaced or followed by in-app signing. Metrics are unknown, support is optional and deal operations are disabled.

## Outside local

| Setting | Purpose |
|---|---|
| `CUSTIVA_DB_PATH` | SQLite file path (default `custiva.sqlite`) |
| `CUSTIVA_JWT_SECRET` | Signs access tokens; 32+ characters |
| `CUSTIVA_OTP_SECRET` | Keys the stored code hashes; 32+ characters |
| `CUSTIVA_GOOGLE_CLIENT_IDS` | Comma-separated; empty disables Google sign-in |

Before onboarding real sellers, resolve the remaining integrations and approvals.

- An `OtpSender` for a real SMS/voice provider. Without one the app needs the local simulation for phone sign-in.
- The real Seller Terms and Privacy Policy, as a migration into `legal_document`. Phone registration and consent require both.
- Approved agreement and annex versions in `agreement_template`, confirmed signing evidence and delivery rules.
- Production Operator authentication, access policies and retention rules for identity and contract files.

## API

The contract is [`docs/api/openapi.yaml`](docs/api/openapi.yaml). The screen map and open design questions are in [`docs/api/README.md`](docs/api/README.md).
