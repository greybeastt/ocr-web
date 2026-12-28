# Asks from the mobile app

What the mobile app needs from the `mobile-dev` server (https://ocr-web-1.onrender.com) to run the full seller flow against it instead of a local backend.

## Blocking

1. **Publish the legal documents**
   `GET /v1/legal-documents/seller_terms` and `privacy_policy` return `404 This document has not been published.` They only come from `db/local/seed.sql`, which runs on `local` only. Phone sign-up (A03) and personal details (A08) need them, so registration stops there, even for email accounts.

2. **A way to log in by phone**
   `POST /v1/auth/otp/challenges` returns `503 OTP_UNAVAILABLE` (`MobileDevOtp`). Either a real SMS/WhatsApp provider, or the fixed `1234` code for test numbers on `mobile-dev` like `local` has.

3. **Operator access**
   `OperatorController` and `LocalOperatorLogin` are `local` only, so no application can be approved, rejected or sent back for fixes. Without it A11–A12c and everything after approval can't be tested. Please enable it on `mobile-dev`, set `CUSTIVA_OPERATOR_PASSWORD` on Render and send me the password privately.

4. **Publish the seller agreement**
   The agreement template is also only in the local seed, so `GET /seller/contract` will fail with `NO_AGREEMENT` (A12d–A12j).

## Setup on Render

5. **ID image storage**
   Uploads need `CUSTIVA_EVIDENCE_KEY` and the evidence directory. Compose requires them, but Render runs the Dockerfile directly. Locally, uploads returned `503 STORAGE_UNAVAILABLE` until they were set.

6. **Persistent disk**
   The database is SQLite in the container. Without a disk, test accounts are lost on every redeploy or restart.

7. **Support WhatsApp number**
   `support` is `null` in the responses, so the app uses its own fallback number.

## Data the designs show but the API doesn't return (not urgent)

- A12d "Your contract": commission, payout schedule, first payout and refund terms.
- A12f "Contract signed": the renewal date.
- A12j "Your signed copy needs a fix": separate signature, photo and name issues. The API gives one reason and one page.
