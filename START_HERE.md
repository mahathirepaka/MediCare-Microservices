# MediCare Health Alliance — start guide

For Windows local startup, follow `FRESH-START-GUIDE.md` and run `START-MEDICARE.ps1`. The launcher starts Eureka first, shares JWT and internal event secrets consistently, then starts all services and the API Gateway. Manual startup notes from the original package are retained below for reference.

# MediCare Health Alliance — start guide

## Requirements
- Java 17
- Maven 3.9+
- MySQL 8 running locally
- Node/browser not required for backend; frontend can be opened with VS Code Live Server

## Configure environment (PowerShell)
Set these variables in **each service terminal** before starting that service. PowerShell variables are terminal-specific.

```powershell
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "YOUR_REAL_MYSQL_PASSWORD"
```

Generate a strong JWT secret once and use the exact same value in Auth and Gateway terminals:

```powershell
$bytes = New-Object byte[] 48
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$secret = [Convert]::ToBase64String($bytes)
$secret
```

Copy that generated value locally into both terminals:

```powershell
$env:JWT_SECRET = "PASTE_THE_SAME_GENERATED_VALUE"
```

Do not use the Razorpay secret as JWT_SECRET. Razorpay credentials belong only in Billing Service:

```powershell
$env:RAZORPAY_KEY_ID = "rzp_test_..."
$env:RAZORPAY_KEY_SECRET = "..."
$env:RAZORPAY_WEBHOOK_SECRET = "..."
```

For AI Service, set `$env:GEMINI_API_KEY` to your Gemini API key.

For appointment/billing notifications and analytics event counts, generate two different random internal keys. Set each key in the Notification/Analytics Service terminal and use the same matching key in Appointment and Billing Service terminals:

```powershell
$env:NOTIFICATION_INTERNAL_KEY = "YOUR_RANDOM_NOTIFICATION_INTERNAL_KEY"
$env:ANALYTICS_INTERNAL_KEY = "YOUR_RANDOM_ANALYTICS_INTERNAL_KEY"
```

The appointment/billing publishers call `http://localhost:8088` and `http://localhost:8089` by default; override `NOTIFICATION_SERVICE_URL` / `ANALYTICS_SERVICE_URL` for another deployment. For production CAPTCHA, configure a real Turnstile site key in the frontend and set `$env:TURNSTILE_ENABLED="true"` and `$env:TURNSTILE_SECRET_KEY` in Auth Service. Turnstile is disabled by default for local development.

## Start order
Open a separate terminal for each service. Start each and wait for its `Started ...Application` message before proceeding:

| Order | Module | Port | Database |
|---:|---|---:|---|
| 1 | eureka-server | 8761 | — |
| 2 | auth-service | 8081 | medicare_auth |
| 3 | doctor-service | 8082 | medicare_doctor |
| 4 | appointment-service | 8083 | medicare_appointment |
| 5 | billing-service | 8084 | medicare_billing |
| 6 | queue-service | 8085 | medicare_queue |
| 7 | ai-service | 8086 | — |
| 8 | medical-record-service | 8087 | medicare_records |
| 9 | notification-service | 8088 | medicare_notifications |
| 10 | analytics-service | 8089 | medicare_analytics |
| 11 | api-gateway | 8080 | — |

From each module directory run `mvn spring-boot:run`. Or from the project root run `mvn -pl eureka-server,auth-service,doctor-service,appointment-service,billing-service,queue-service,ai-service,medical-record-service,notification-service,analytics-service,api-gateway -am test` to build/test the reactor. Gateway should be started last.

## Frontend
Open `frontend/index.html` with VS Code Live Server. All browser API requests go through `http://localhost:8080`.

## Feature overview
- Existing doctor directory, slot booking, waitlist, invoice and service discovery retained.
- Queue tokens are tied to the signed-in email; patient identity is not accepted from the browser request body.
- Gemini chat and pasted-text medical report explanation are available when `GEMINI_API_KEY` is configured.
- Medical records support PDF/JPEG/PNG/TXT upload, list, download and delete. Max file size is 10 MB. Local file storage is a development/demo implementation only.
- In-app notifications support listing and marking read. Appointment booking/cancellation/waitlist promotion and invoice/payment changes publish best-effort in-app notifications and analytics events when `NOTIFICATION_INTERNAL_KEY` and `ANALYTICS_INTERNAL_KEY` are configured in Appointment and Billing Service terminals. A notification/analytics outage does not block booking or payment.
- Admin analytics summarizes events posted to `/api/analytics/events`; event producers are connected for appointment and billing workflows; auth events are not currently ingested.
- Turnstile server verification is implemented but disabled by default. Enable only after configuring real Cloudflare site/secret keys.

## Validate
Run `mvn clean test` from the root. Then inspect Eureka at `http://localhost:8761`. Check service routes through `http://localhost:8080` only after Gateway is up.

**Do not use real patient data in this demo.** Medical file storage is not encrypted at rest and lacks production-grade audit, retention, malware scanning and secure object-storage controls. AI report explanations are educational only, not diagnosis or treatment advice.
