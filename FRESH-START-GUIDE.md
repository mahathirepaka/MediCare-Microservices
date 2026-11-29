# MediCare Advanced — Fresh Local Build

This is a cleaned-up launch package based on the project ZIP you supplied. It retains the existing Java services and frontend, and adds a Windows PowerShell launcher that passes one consistent set of environment variables to every service and waits for Eureka before launching the rest.

## Before starting

Install and verify:
- JDK 17 (set `JAVA_HOME` and `PATH` to JDK 17)
- Apache Maven 3.9+
- MySQL 8, running on `localhost:3306`
- VS Code and the Live Server extension (for the frontend)

The launcher checks Java, Maven and MySQL reachability. It cannot install these prerequisites or know your local MySQL password.

## Fresh start (recommended)

1. Extract this ZIP to a new folder, for example `C:\MediCare-Fresh`.
2. Do not copy old `target` folders or old `.env` files into it.
3. Start MySQL.
4. In File Explorer, open the extracted `MediCare-Advanced` folder.
5. Right-click `START-MEDICARE.ps1` and choose **Run with PowerShell**. If script execution is blocked, open PowerShell in this folder and run:
   `powershell -ExecutionPolicy Bypass -File .\START-MEDICARE.ps1`
6. Enter your MySQL username and password when prompted. The password is not written to disk.
7. Optionally enter Gemini and Razorpay TEST credentials. Press Enter to skip optional integrations.
8. The script starts Eureka first and waits for it to respond before starting the nine application services and finally the API Gateway. A separate PowerShell window is opened for each service.
9. Keep all service windows open.

## Start order and ports

| Service | Port |
|---|---:|
| Eureka Server | 8761 |
| Auth Service | 8081 |
| Doctor Service | 8082 |
| Appointment Service | 8083 |
| Billing Service | 8084 |
| Queue Service | 8085 |
| AI Service | 8086 |
| Medical Record Service | 8087 |
| Notification Service | 8088 |
| Analytics Service | 8089 |
| API Gateway | 8080 |

## Verify

- Eureka: http://localhost:8761
- Gateway health: http://localhost:8080/actuator/health
- Or run `.\CHECK-MEDICARE-PORTS.ps1` in PowerShell to see which ports are listening.
- Open `frontend/index.html` with VS Code Live Server. API calls should go through `http://localhost:8080`.

## Important: what this package does and does not guarantee

I inspected the supplied archive and added consistent startup orchestration for its existing modules. I have **not** run the complete Spring Boot/Maven build against your Windows machine, MySQL installation, or external API credentials. Therefore I cannot honestly guarantee that every service will start without any environment-specific error. If a service window exits, the first meaningful `Caused by:` or `[ERROR]` line in that service's terminal is the next thing to diagnose.

The launcher generates one strong random `JWT_SECRET` per run and shares it with Auth and Gateway. It also generates matching notification/analytics internal keys for the relevant producer and receiver services. These values are held in the parent PowerShell process and inherited by each service window; they are not saved in the ZIP. If you close the Auth or Gateway windows or restart only one of them, rerun the whole stack launcher so both use the same JWT secret.

MySQL databases are created by the configured JDBC URLs where the MySQL user has permission. If your MySQL password is wrong, the affected database-backed services will fail and show an authentication error.

Optional services:
- AI chat requires a valid Gemini API key.
- Razorpay payment processing requires valid TEST credentials; leave blank to skip payment integration.
- Turnstile remains disabled for local development.

## Demo safety

Use synthetic/demo records only. Local medical-record file storage is a development implementation and is not encrypted at rest or hardened for production. AI output is educational and is not a diagnosis or treatment recommendation. Do not use real patient information.
