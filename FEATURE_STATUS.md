# MediCare feature status (updated build)

## Included in this package
- Existing Auth, Doctor, Appointment, Billing, Eureka and API Gateway modules preserved.
- Existing Queue Service preserved and hardened so patient identity comes from gateway identity headers.
- Existing Gemini AI service preserved, database auto-configuration removed, and report-text explanation endpoint added.
- Medical Record Service: upload/list/download/delete own records; 10 MB limit; PDF/JPEG/PNG/TXT allowlist; metadata DB + local file storage.
- Notification Service: in-app list/unread count/mark-read and internal-key-protected create endpoint; appointment and billing workflows send best-effort events when internal keys are configured.
- Analytics Service: internal-key-protected event ingestion and ADMIN-only 30-day event summary; appointment and billing workflows publish best-effort events when the analytics key is configured.
- Auth Service: optional server-side Cloudflare Turnstile Siteverify; public self-registration continues to be PATIENT-only.
- Frontend: medical records, AI chat/report explanation, queue token, notifications, admin analytics views.
- JWT constructors now fail early with a clear minimum-length message; same key must be set in Auth and Gateway.

## Not yet complete / must not be represented as production-ready
- Auth-service registration/login events are not yet published to analytics; appointment and billing events are published best-effort when configured.
- Notification producers for booking/cancellation/payment and SMS/email/push transports are not wired; notification service currently exposes in-app primitives.
- Turnstile UI site key must be configured by the deployer; server verification is disabled by default for local development.
- Medical file storage is local filesystem demo storage, not encrypted-at-rest or audited healthcare storage. Do not use real patient records in this demo deployment.
- Report explanation accepts pasted report text; automated PDF OCR/text extraction is not included.
- Automated full-stack contract tests, load tests, penetration tests and real payment webhook verification still require execution and review.
- Razorpay credentials are required to instantiate the current Billing Service; use test credentials only while developing.

## Ports
8761 Eureka; 8080 Gateway; 8081 Auth; 8082 Doctor; 8083 Appointment; 8084 Billing; 8085 Queue; 8086 AI; 8087 Medical Records; 8088 Notifications; 8089 Analytics.
