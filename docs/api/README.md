# Seller onboarding API contracts

The contract is in [`openapi.yaml`](./openapi.yaml). It covers the original 24 registration screenshots and Batch 01 through signing and activation. This copy is the source of truth; `ContractTest` fails when the code and the contract list different endpoints.

## Screen map

| Image | Screen | Calls |
|---|---|---|
| 1-3 | A01a-c Onboarding slides | None (static) |
| 4 | A01d Welcome | Local and private mobile email/password sign-up and sign-in. Google deferred |
| 5 | A02 Sign in | `POST /auth/otp/challenges` (`sign_in`) |
| 6 | A03 Add phone number | `GET /legal-documents/seller_terms`, `GET /legal-documents/privacy_policy`, `POST /auth/otp/challenges` (`sign_up`) |
| 7-9 | A04a-c Verify code | `POST /auth/otp/challenges/{id}/verify`, `POST .../resend` |
| 10 | A05 What are you offering? | `PUT /seller/onboarding/offering` |
| 11 | A06 Seller type | `GET /catalog/seller-types`, `PUT /seller/onboarding/seller-type` |
| 12 | A07 (old) | Marked "Do not build"; skipped |
| 19 | A07a Individual / business | `GET /catalog/options`, `PUT /seller/onboarding/shop-details` (`market`) |
| 20-21 | A07b-1, A07b-2 Trainer / academy | Same, `education` |
| 22-23 | A07c-1, A07c-2 Workshop | Same, `workshop` |
| 24 | A07b (old) | Marked "Do not build"; skipped |
| 13-14 | A08a, A08b Personal details | `GET /locations/countries`, `GET /locations/governorates`, `GET /catalog/options?group=job_titles`, `PUT /seller/onboarding/personal-details` |
| 15, 18 | A09a, A09d Branches | `GET /seller/onboarding`, `POST /seller/onboarding/branches/confirm` |
| 16 | A09b Map search | `GET /locations/search`, `GET /locations/reverse-geocode` |
| 17 | A09c Branch address | `GET /locations/governorates`, `GET /locations/cities`, `PUT /seller/onboarding/branches/{slot}` |
| A10a–d | Identity images | `GET /seller/application`, `PUT` or `GET /seller/application/id-images/{side}`, `POST /seller/application/submissions` |
| A11, A12a–c, A14a/d/e | Application result | `GET /seller/application` returns progress and the current verdict time in `decidedAt`. A12c uses `reviewRequestUntil` only for reconsideration. The fresh application date is unknown. After the last fix, Home, session, onboarding and application show `resubmit` until confirmation. Correct a flagged number with PATCH on that path. Replace flagged images with PUT, then reuse submissions. POST `/seller/application/review-requests` for reconsideration. |
| A12a, A13 | Consent and plan | PUT `/seller/consents/{type}`, optional GET and PUT `/seller/discount-selection` |
| A12d–f | Agreement and receipt | GET `/seller/contract`, GET `/seller/contract/document` for the blank PDF, POST `/seller/contract/signatures` |
| A12g–j | Paper signing | PUT or DELETE `/seller/contract/paper-copy`, POST `/seller/contract/signature-checks`. Review with the Operator queue |
| A14a–e, A15 | Home and optional support | GET `/seller/home` |

Review ownership comes from the submitted record. Any authorised Operator may open pending cases of the permitted kind, except their own. The first valid decision closes the case. Only its author can replay that decision. The seller sees the saved result without internal reviewer details. A returned paper copy leaves the application verdict intact.

`GET /seller/onboarding` also resumes a half-finished registration at any step.

## Operator access for A11 and A12

Figma describes the seller outcomes. The local server provides one staff identity. Set `CUSTIVA_OPERATOR_PASSWORD` to a separate random value of at least 16 characters. Without it, login is disabled. POST `/auth/operator` with a JSON password and use the returned bearer token on Operator routes only. It expires in 15 minutes or on restart. Seller credentials cannot grant staff access. Leave production staff authentication disabled until an identity provider is agreed.

Use GET `/operator/reviews?kind=application` for pending applications. Set `CUSTIVA_OPERATOR_PAPER_CHECKS=false` to remove the paper review grant. Pass nextCursor as cursor to continue. Open directly with GET `/operator/reviews/{id}`. Use the review ETag for decisions. GET `/operator/reviews/{id}/evidence/{item}` requires a pending review and a separate grant. Set `CUSTIVA_OPERATOR_EVIDENCE=false` to disable private images.

POST `/operator/reviews/{id}/decisions` with the current review ETag in If-Match and a unique Idempotency-Key. Send an outcome and reason. For fixes_needed include corrections with individual target and reason. Only front, back and commercialRegisterNumber can reopen. Corrections retain queue order and start a 24-hour target on resubmission. Rejections allow one request strictly before 336 elapsed hours. Approval returns the registered categories and a next step for agreement review. No deal privileges follow. Decision delivery is a local stub.

A08a shows CEO. The five additional job titles are provisional catalog entries pending Q28.

## Local sign-in

A01d–A04 support synthetic test accounts. In private `mobile-dev`, use email/password. OTP delivery returns 503 until a provider is configured. Google has no configured audience. Phone registration and consent require published documents.

- `POST /auth/password/sign-up` and `POST /auth/password/sign-in`: email and password instead of Google. They return the same `Session`.
- Local only, `GET /auth/otp/codes/{phone}`: the last code sent to a phone, for A04.

A03 records current terms and privacy versions on successful verification. At A08, supply either version if missing or outdated. A06 returns minBranchCount and requiredEvidence. Recheck them after every type change.

## Decisions and open questions

Each row says what the contract does today, so work can start before it is answered.

| # | The design says | The contract assumes |
|---|---|---|
| 1 | The text says 6-digit code; A04 draws 4 boxes | 4 digits, fixed to 1234 locally only |
| 2 | A04a's correct code leads to A05, even for a returning seller | Route by `onboarding.currentStep`; a finished seller goes to the app home |
| 3 | Deferred Google sign-up skips phone and terms ("to be confirmed") | Allowed. Phone stays null; terms are accepted at A08. Nothing collects the phone later |
| 4 | Tax card and commercial register are required for everyone, including individuals working from home; A06 says documents depend on type | Require both for business owners and institutions. Optional for the other three types |
| 5 | "Both" sellers still see one shop details form, chosen by seller type | One form, so a "Both" individual seller never says what they teach |
| 6 | A05 says the offering limits seller types; A06 shows all five and gives no mapping | Market: individual, business owner, maker. Educational & services: educator, institution, maker. Both: all. Defined in `SellerType` |
| 7 | Business Owner uses the A07a list ("assumed") | Yes |
| 8 | Confirm is enabled with 1 of 5 branches filled | At least one branch is enough |
| 9 | Number of branches is required, with no option for online-only sellers | Minimum zero per type. Zero skips branches. Positive counts require one saved branch |
| 10 | Social media is optional on A08a, required on A08b | Optional |
| 11 | A09c marks no field as required | Pin, governorate, city and address details are required; landmark, phone and name are optional |
| 12 | A09c shows a "Workshop" chip with no explanation | Left out |
| 13 | "Seller type cannot be changed casually" | Editable in draft. First submission locks offering and seller type |
| 14 | Commercial register format is unclear (`12458 — 9331`) | Free text up to 30 characters |
| 15 | No resend wait time is shown | The server returns `resendAvailableAt` with a configurable 60-second default |

The 2-try limit comes from reading A04a and A04b together: one wrong try leaves 1, and the voice call is offered after the second.

## ID images and submission

Use the signed-in seller’s token. After reaching `documents`, upload either side without a version header. A retake replaces that side only after a successful save. A discarded camera preview has no server effect. Pass the current application ETag in If-Match for submission, register corrections and second review requests. Upload one multipart `file` to `front` or `back`. JPEG and PNG up to 5 MiB and 16 megapixels each are working limits. GET a side only while editing. Reload after a failed request. Never log images or send capture metadata.

Confirmation submits immediately. POST with no body and a new Idempotency-Key. Repeat the original key and If-Match after a timeout to replay the receipt. A different key cannot create a second submission. Registration becomes read-only. A11 reads `under_review` with no estimated date until one is known. This does not activate the seller.

## Map provider

Set `CUSTIVA_MAPS_URL` to an approved Nominatim-compatible base URL with search and reverse endpoints. The adapter requests English Egyptian addresses and matches known place names to catalog IDs. Unmatched IDs remain null for manual selection. A missing or unavailable provider returns 503. Tests use a local HTTP fixture.

## Agreement and activation

Use the approved seller’s bearer token. Pass the current contract ETag in If-Match when signing or sending a copy for review. The header is optional for ID uploads, attaching or replacing paper copies, and deleting unsent copies. Without a header the latest permitted write wins. A stale header returns 412. Omitting a required header returns 428. After approval, GET or PUT `/seller/discount-selection` separately. This replaces the former contract subresource. No If-Match is needed. The latest saved choice wins and has no effect on signing, receipts, uploads or activation. V10 copies existing preferences and preserves old snapshots. The first two options take a percentage above 0 through 100 pending confirmation. The combined option takes no rate. Pricing and renewal rules remain open.

For digital signing submit the full name, agreementVersion, refundVersion, offersVersion and agreed=true with a new Idempotency-Key. An identical retry returns the original receipt. The name is a declaration. The demo binds it to the authenticated seller and time. No automated ID matching or email delivery. A signed seller needs current terms and privacy for activation. Home grants no deal operations. Set CUSTIVA_SUPPORT_WHATSAPP only after confirming A15.

Upload a signed PDF, JPEG or PNG (10 MB maximum) as multipart file. Confirm the returned copyId and agreementVersion with signedConfirmed=true. The attachment stays fixed until review. A 24-hour target is informational. Filter the review queue by kind=paper_signature or omit kind to list both types. Open the pending check and fetch evidence/paper_copy. Decisions accept signed or copy_rejected with a reason and optional affectedPage for rejection. A returned seller can sign digitally or replace the copy. Physical delivery does not gate activation. The document endpoint always serves the same blank PDF, even after signing. The receipt is in GET /seller/contract. Operator evidence access stays separate. Paper receipts show the registered seller name and Operator acceptance time. The physical signing time is unknown. GET /seller/application, GET /seller/onboarding and GET /seller/home point to the same signing action.

## Recheck the Batch 01 demo

Run `./mvnw -Dtest=SellerJourneyTest test` with Docker available. The trainer case resumes after a corrected ID and checks the digital receipt. The business owner case confirms one of five branches and replaces a returned paper copy. Both use synthetic images and local draft agreements.

Run `./mvnw verify` for the complete suite. ContractTest checks paths and methods. When changing a response, also compare actual JSON with the corresponding OpenAPI schema.

## Not covered

- Production legal content, signature verification requirements and external delivery.
- A13 Terms screen: the endpoint is inferred from the link on A03.
- Vouchers/offers: A01c mentions selling offers and scanning them, but no screen shows this.
