# MediCare integrated upgrade package

This package combines the supplied MediCare backend and updated frontend, adds Queue Service (port 8085) and Gemini AI Service (port 8086), and routes `/api/queue/**` and `/api/ai/**` through the gateway. Existing services and Razorpay source are retained.

## Setup
1. Install JDK 17+, Maven 3.9+, and MySQL 8+.
2. Create a local `.env` from `.env.example`; populate credentials locally. Do not commit `.env`.
3. Configure `JWT_SECRET` consistently for Auth and Gateway; rotate any previously exposed signing/payment credentials.
4. Create databases `medicare_auth`, `medicare_doctor`, `medicare_appointment`, `medicare_billing`, `medicare_queue` or allow configured createDatabaseIfNotExist.
5. Start Eureka, Auth, Doctor, Appointment, Billing, Queue, AI, then Gateway.
6. Serve the `frontend` directory with a local static server. The frontend API base defaults to localhost:8080; check `frontend/js/api.js` if your setup differs.

## New APIs
- `POST /api/queue/tokens` JSON `{ "patientId":"...", "department":"Cardiology" }`
- `GET /api/queue/tokens/{id}` queue position
- `GET /api/queue/departments/{department}` today's department queue
- `GET /api/queue/patients/{patientId}` patient token history
- `PATCH /api/queue/tokens/{id}/status?value=CALLED|SKIPPED|COMPLETED|CANCELLED`
- `POST /api/ai/chat` JSON `{ "message":"..." }`

## Important implementation limits
- Cloudflare Turnstile still requires account-specific site/secret keys and server-side Siteverify wiring; this build does not claim CAPTCHA is active.
- Queue endpoints need production authorization hardening: currently the queue controller is a functional service API, not a complete hospital-grade access-control workflow. Restrict Admin-only status transitions and bind patient identity to verified JWT claims before production.
- Gemini requires `GEMINI_API_KEY`; without it the service returns HTTP 503. Medical report upload/OCR is not implemented in this package.
- Notifications, medical-record storage, analytics dashboards, complete role matrix, contract tests, and full CRUD/load-balancing test coverage remain follow-up work.
- The original services' existing tests are retained; no full Maven build was run in this environment. Run `mvn test` in each service after configuring Java/Maven.

## Evaluation rubric readiness
- Existing unit/integration tests retained; contract testing not complete.
- Existing CRUD operations retained; load-balancing verification not completed.
- JWT implementation retained with secrets externalized in gateway/auth config; perform end-to-end role tests before claiming robust security.
- GitHub/LinkedIn URL fields must be connected to real profile/article URLs by project owner; no links were invented.

This is an integrated development build, not a certified production deployment.
