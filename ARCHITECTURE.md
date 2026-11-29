# Architecture

## Services

| Service | Port | Owns | Database schema |
|---|---|---|---|
| Eureka Server | 8761 | the service registry | — |
| API Gateway | 8080 | routing + JWT verification | — |
| Auth Service | 8081 | users, tokens | `medicare_auth` |
| Doctor Service | 8082 | doctor profiles, slots | `medicare_doctor` |
| Appointment Service | 8083 | bookings, waitlist | `medicare_appointment` |
| Billing Service | 8084 | invoices, pricing | `medicare_billing` |

## How a booking travels through the system

```
Browser / Postman
        |
        |  Authorization: Bearer <JWT>
        v
   API GATEWAY  (8080)
        |  verifies the token ONCE
        |  adds X-User-Email / X-User-Role / X-User-Id
        v
 APPOINTMENT SERVICE (8083)
        |
        +---> DOCTOR SERVICE (8082)   reserve the slot   [optimistic lock]
        |
        +---> BILLING SERVICE (8084)  create the invoice
                     |
                     +---> DOCTOR SERVICE (8082)  read the fee
```

Every arrow is found through Eureka by service NAME, never by address.

## Why the gateway checks the token and the others do not

Verifying a JWT in five places means five chances to get it wrong. The gateway does it
once and passes the result down as headers. Doctor, Appointment and Billing simply trust
those headers, because in a real deployment only the gateway is reachable from outside —
they sit on a private network.

## Why four separate schemas

This is the **database-per-service** pattern. Each service owns its own tables and no
service reads another's directly. If everything shared one schema, changing a column
could break three other services and you would not really have microservices — you would
have one application split across independent service processes.

## The three features that go beyond CRUD

### 1. Optimistic locking — double booking is impossible

`Slot` carries a `@Version` number. Every update checks that the version still matches
what was read. Two simultaneous bookings both read version 3; both try to save version 4;
the database lets exactly one through and the other fails automatically.

The loser gets **409 Conflict** with a readable message. No manual locks, no race.

### 2. Automatic waitlist

If a slot is taken, a patient can queue for it. When the holder cancels, the oldest
waiting patient is turned into a real appointment immediately, with their own invoice.
The slot never returns to AVAILABLE — it simply changes hands.

### 3. Circuit breaker, with two different failure policies

Resilience4j guards both outgoing calls, but the fallbacks differ on purpose:

- **Doctor Service down** → booking fails fast with a clear message. It has to: without a
  reserved slot there is no appointment.
- **Billing Service down** → the booking **succeeds** with a PENDING invoice. The patient
  already holds the slot; refusing the booking over an invoice would be the wrong
  trade-off.

Deciding which failures are fatal and which are tolerable is the actual engineering here.

## Security summary

| Layer | Protection |
|---|---|
| Password storage | BCrypt, strength 12 |
| Password policy | 8+ chars, upper, lower, digit, special — enforced server-side |
| Brute force | account locked 15 minutes after 5 failures |
| Token lifetime | access 15 min, refresh 7 days |
| Token misuse | a refresh token cannot call APIs |
| Entry point | only the gateway is public |
| Authorisation | role from the JWT, checked per endpoint |
| Identity spoofing | patient email is read from the token, never from the request body |

## Load balancing

`lb://DOCTOR-SERVICE` in the gateway and `@FeignClient(name = "DOCTOR-SERVICE")` both
resolve through Eureka. Start a second copy of Doctor Service on another port and calls
are shared between the two automatically — no configuration change anywhere.

To demonstrate: run `doctor-service` again with `-Dserver.port=8092`. Both instances
appear in Eureka under `DOCTOR-SERVICE`, and requests alternate between them.


## Live service inventory endpoint

The API Gateway exposes an authenticated platform endpoint at `GET /api/platform/services`. It uses Spring Cloud `DiscoveryClient` to return the registered service IDs and their registered instances (host, port and instance count). Eureka Server is included as the registry component itself; it is not expected to register as a Eureka client. The frontend's Microservices control center consumes this endpoint through the gateway. The displayed `UP` state means Eureka currently reports a registered instance; it is not a deep application health probe.


## Added modules and important limitations

- Queue tokens are associated with the authenticated email supplied by the gateway, not a patient ID supplied in the body. Staff-only actions check the propagated role.
- AI Service is stateless and has no database. It calls Gemini only when `GEMINI_API_KEY` is configured. Report explanation is educational only.
- Medical Record Service stores files on local disk and metadata in its own database. This is a development/demo implementation, not compliant production storage; encryption at rest, malware scanning, retention controls, audit trails and private object storage are still required before real patient data is used.
- Notification Service supports in-app notification read/list/create. SMS, email, push delivery and automatic booking/payment event producers remain integration work.
- Analytics Service stores and summarizes explicitly ingested events. Automatic event publishing from all business services is not yet wired, so its dashboard is only as complete as the event feed.
- Turnstile verification is optional for local development and must be enabled with real Cloudflare keys for deployment.
