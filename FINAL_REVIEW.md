# MediCare Health Alliance — Final Review Evidence Guide

This guide maps the supplied final-review rubric to the implementation and the evidence to show during the presentation. The target levels below are presentation goals, not a guarantee of marks.

## 1. Problem Analysis and Requirement Specification — target Level 1 (10)

**Problem:** Healthcare appointment scheduling and consultation billing need coordinated workflows, reliable availability, secure patient identity, and independent service ownership.

**Actors:** Patient, Doctor, Administrator.

**Functional requirements:** account registration/login; browse doctors; view slots; book/cancel appointments; join a waitlist; generate and view invoices; administer doctors and slots.

**Non-functional requirements:** JWT-based access control; password hashing and lockout; service discovery; centralized routing; concurrency-safe slot reservation; resilient downstream calls; database-per-service isolation.

**Evidence:** demonstrate registration/login, doctor search, booking, cancellation/waitlist behavior, invoice generation, and the Architecture view.

## 2. Microservice Identification and Service Discovery — target Level 1 (10)

| Component | Port | Responsibility |
|---|---:|---|
| Eureka Server | 8761 | Service registry and discovery |
| API Gateway | 8080 | Single entry point, routing and JWT verification |
| Auth Service | 8081 | Users and tokens |
| Doctor Service | 8082 | Doctor profiles and slots |
| Appointment Service | 8083 | Bookings and waitlist |
| Billing Service | 8084 | Invoices and pricing |

**Evidence:** open the Microservices control center. It calls `GET /api/platform/services` on the gateway, which reads registered application services through Spring Cloud `DiscoveryClient`. Eureka is shown as the registry itself because it is not expected to register as a client. Instance status reflects the registry's registered instances, not a deep health check of each process.

## 3. API Gateway Configuration — target Level 1 (10)

The frontend sends API requests to `http://localhost:8080`. Configured routes:

- `/api/auth/**` → `lb://AUTH-SERVICE`
- `/api/doctors/**` → `lb://DOCTOR-SERVICE`
- `/api/appointments/**` → `lb://APPOINTMENT-SERVICE`
- `/api/billing/**` → `lb://BILLING-SERVICE`

The gateway JWT filter verifies access tokens, rejects refresh tokens as API credentials, and propagates trusted user identity headers. CORS supports browser preflight requests.

**Evidence:** sign in, perform a doctor lookup or booking, and explain how the gateway resolves the logical service name through Eureka.

## 4. LinkedIn Article with DTI Concepts and Review — target Level 1 (10)

**Suggested title:** Building MediCare Health Alliance: A Secure, Resilient Healthcare Platform Using Spring Boot Microservices

**Suggested article outline:**
1. Problem statement and requirements.
2. Eleven-component architecture and service boundaries.
3. Eureka service discovery and gateway routing.
4. JWT security and identity propagation.
5. Appointment workflow, optimistic locking and waitlist promotion.
6. Circuit breaker and fallback policies.
7. Database-per-service pattern.
8. Testing, screenshots, lessons learned and future improvements.
9. Survey findings or review feedback and how they were addressed.
10. Public GitHub repository URL.

**Before submission:** publish the article on LinkedIn, insert the actual public GitHub repository URL, add genuine screenshots of your running system, and verify that the repository is accessible. The application provides a copyable article outline but does not publish externally.

## Suggested final-review demonstration order

1. Sign in to MediCare.
2. Open Microservices and show all eleven components / registered instances.
3. Open Architecture and explain service boundaries and database ownership.
4. Demonstrate doctor discovery and an appointment booking.
5. Explain gateway JWT verification and `lb://` routing.
6. Open Final Review & Rubric and walk through all four criteria.
7. Show the published LinkedIn article and public GitHub repository.


## Additional platform capabilities in this updated package

- Cloudflare Turnstile server verification is available for registration/login when enabled and configured with real keys.
- Gemini chat and pasted-text medical report explanation are available through AI Service.
- Patient-owned medical record file management is available through Medical Record Service.
- In-app notifications are generated best-effort for appointment and billing lifecycle events when internal keys are configured.
- Admin analytics summarizes appointment and billing events received by Analytics Service.
- Hospital queue tokens are associated with the authenticated account email.

Do not claim that local file storage is production-grade medical-record storage. Do not present AI output as diagnosis or treatment.
