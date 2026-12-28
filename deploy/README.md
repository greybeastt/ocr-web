# Run the private mobile API with Docker Compose

Run these commands from the backend root. CI only runs Maven tests on pull requests targeting `dev` or `main`.

## First start

Use a fresh installation for synthetic test accounts. The volumes start empty. This setup does not import old PostgreSQL records or files from the previous evidence directory.

Generate secrets once and save a secure copy. Losing the evidence key makes uploaded files unreadable.

```sh
(umask 077
 set -Ce
 {
   for name in CUSTIVA_JWT_SECRET CUSTIVA_OTP_SECRET CUSTIVA_EVIDENCE_KEY
   do
     printf '%s=%s\n' "$name" "$(openssl rand -base64 32)"
   done
 } > .env)
docker compose up -d --build
docker compose logs -f api
```

If you already have a backend `.env`, keep it and check the three entries against [the example](.env.example).

Check `http://127.0.0.1:18081/actuator/health`. Use `/v1` for API calls and `/swagger-ui.html` for Swagger. Keep access private through an SSH tunnel or VPN.

The image defaults to the `mobile-dev` profile. Set `SPRING_PROFILES_ACTIVE` to override it. This profile supports email and password, and phone sign-in with the fixed code 1234. It seeds test terms, privacy and agreement drafts. Set `CUSTIVA_OPERATOR_PASSWORD` (16+ characters) to enable Operator login. See the [requirements for real sellers](../README.md#outside-local).

## Updates and backups

Run `docker compose up -d --build` again after changing the code. Use a single API container. Its one pooled connection serializes transactions.

The named volume `sqlite` stores the database and WAL files under `/data/sqlite`. The `evidence` volume stores encrypted uploads under `/data/evidence`. Stop the API before backing up both volumes together. Store the secrets separately. Use `docker compose down` to stop and remove containers. Adding `-v` deletes the data.
