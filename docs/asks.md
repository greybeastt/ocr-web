# Asks from the mobile app

What the mobile app needs from the `mobile-dev` server (https://ocr-web-1.onrender.com) to run the full seller flow against it instead of a local backend.

## Done in code

- Test terms, privacy and agreement drafts are seeded on `mobile-dev` (`db/mobile-dev/seed.sql`), so A03, A08 and A12d–A12j can run.
- Phone sign-in works on `mobile-dev` with the fixed code `1234`, like `local`. No SMS is sent.
- Operator login and the review queue are enabled on `mobile-dev`. They stay off until a password is set.

## Still needed on Render

1. **Operator password**
   Set `CUSTIVA_OPERATOR_PASSWORD` (at least 16 characters) and send it to me privately. Without it no application can be approved, rejected or sent back for fixes.

2. **Persistent disk**
   The database is SQLite in the container. Without a disk, test accounts are lost on every redeploy or restart.

3. **Support WhatsApp number**
   Set `CUSTIVA_SUPPORT_WHATSAPP`. `support` is `null` in the responses, so the app uses its own fallback number.

## Data the designs show but the API doesn't return (not urgent)

- A12d "Your contract": commission, payout schedule, first payout and refund terms.
- A12f "Contract signed": the renewal date.
- A12j "Your signed copy needs a fix": separate signature, photo and name issues. The API gives one reason and one page.
