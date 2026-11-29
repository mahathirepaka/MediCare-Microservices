# MediCare local development launcher (Windows PowerShell)
$ErrorActionPreference = "Continue"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host ""
Write-Host "==========================================" -ForegroundColor Cyan
Write-Host "       MediCare - Local Startup" -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

function Require-Command([string]$Name) {
    if (-not (Get-Command $Name -ErrorAction SilentlyContinue)) {
        throw "$Name was not found. Install it and reopen PowerShell."
    }
}
Require-Command "java"
Require-Command "mvn"

$javaVersion = (& java -version 2>&1 | Select-Object -First 1)
Write-Host "Java: $javaVersion"
$mvnVersion = (& mvn -version 2>&1 | Select-Object -First 1)
Write-Host "Maven: $mvnVersion"

# Check Java major version.
$javaText = (& java -version 2>&1 | Out-String)
if ($javaText -notmatch 'version "17(\.|")') {
    Write-Warning "This project targets Java 17. Your active Java version may be incompatible. Set JAVA_HOME/PATH to JDK 17 before continuing."
    $continue = Read-Host "Continue anyway? (y/N)"
    if ($continue -notmatch '^(y|yes)$') { exit 1 }
}

# Check MySQL TCP listener; database names are created by the service JDBC URLs.
$mysql = Test-NetConnection -ComputerName "localhost" -Port 3306 -WarningAction SilentlyContinue
if (-not $mysql.TcpTestSucceeded) {
    Write-Host "MySQL is not reachable on localhost:3306." -ForegroundColor Red
    Write-Host "Start your MySQL 8 service first, then run this script again."
    Read-Host "Press Enter to exit"
    exit 1
}

# Credentials are inherited by child PowerShell processes; they are never saved in this project.
$env:DB_USERNAME = Read-Host "MySQL username [root]"
if ([string]::IsNullOrWhiteSpace($env:DB_USERNAME)) { $env:DB_USERNAME = "root" }
$secureDbPassword = Read-Host "MySQL password (input hidden)" -AsSecureString
$env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto(
    [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureDbPassword)
)

# A single strong signing secret is shared by Auth and Gateway.
$bytes = New-Object byte[] 48
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$env:JWT_SECRET = [Convert]::ToBase64String($bytes)
$rng.Dispose()

# Internal event keys: each publisher and receiver gets the same value.
$env:NOTIFICATION_INTERNAL_KEY = [Guid]::NewGuid().ToString("N") + [Guid]::NewGuid().ToString("N")
$env:ANALYTICS_INTERNAL_KEY = [Guid]::NewGuid().ToString("N") + [Guid]::NewGuid().ToString("N")

# Optional integrations. Empty values leave these integrations disabled.
$env:GEMINI_API_KEY = Read-Host "Gemini API key (optional; press Enter to skip)"
$env:RAZORPAY_KEY_ID = Read-Host "Razorpay test Key ID (optional; press Enter to skip)"
$env:RAZORPAY_KEY_SECRET = ""
$env:RAZORPAY_WEBHOOK_SECRET = ""
if (-not [string]::IsNullOrWhiteSpace($env:RAZORPAY_KEY_ID)) {
    $env:RAZORPAY_KEY_SECRET = Read-Host "Razorpay test Key Secret (input hidden)"
}

function Start-ServiceWindow([string]$Module, [string]$DisplayName) {
    $modulePath = Join-Path $Root $Module
    if (-not (Test-Path (Join-Path $modulePath "pom.xml"))) {
        throw "Missing module folder or pom.xml: $modulePath"
    }
    $escapedPath = $modulePath.Replace("'", "''")
    $cmd = "Set-Location -LiteralPath '$escapedPath'; Write-Host 'Starting $DisplayName...' -ForegroundColor Cyan; mvn spring-boot:run"
    Start-Process -FilePath "powershell.exe" -WorkingDirectory $modulePath -ArgumentList @(
        "-NoExit", "-ExecutionPolicy", "Bypass", "-Command", $cmd
    ) | Out-Null
    Write-Host "Launched $DisplayName" -ForegroundColor Green
}

# Do not launch Gateway until Eureka has actually accepted HTTP connections.
Start-ServiceWindow "eureka-server" "Eureka Server (8761)"
Write-Host "Waiting for Eureka at http://localhost:8761 ..."
$eurekaReady = $false
for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Seconds 2
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:8761/" -UseBasicParsing -TimeoutSec 2
        if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 500) {
            $eurekaReady = $true
            break
        }
    } catch {}
}
if (-not $eurekaReady) {
    Write-Host "Eureka did not become reachable. Gateway and other services were NOT launched." -ForegroundColor Red
    Write-Host "Check the Eureka terminal for the first startup error."
    Read-Host "Press Enter to exit"
    exit 1
}
Write-Host "Eureka is reachable." -ForegroundColor Green

$services = @(
    [pscustomobject]@{ Module = "auth-service"; Name = "Auth Service (8081)" },
    [pscustomobject]@{ Module = "doctor-service"; Name = "Doctor Service (8082)" },
    [pscustomobject]@{ Module = "appointment-service"; Name = "Appointment Service (8083)" },
    [pscustomobject]@{ Module = "billing-service"; Name = "Billing Service (8084)" },
    [pscustomobject]@{ Module = "queue-service"; Name = "Queue Service (8085)" },
    [pscustomobject]@{ Module = "ai-service"; Name = "AI Service (8086)" },
    [pscustomobject]@{ Module = "medical-record-service"; Name = "Medical Record Service (8087)" },
    [pscustomobject]@{ Module = "notification-service"; Name = "Notification Service (8088)" },
    [pscustomobject]@{ Module = "analytics-service"; Name = "Analytics Service (8089)" }
)
foreach ($svc in $services) {
    Start-ServiceWindow $svc.Module $svc.Name
    Start-Sleep -Seconds 3
}
# Allow registration attempts to begin before Gateway starts.
Start-Sleep -Seconds 12
Start-ServiceWindow "api-gateway" "API Gateway (8080)"

Write-Host ""
Write-Host "Startup windows launched." -ForegroundColor Green
Write-Host "Eureka dashboard: http://localhost:8761"
Write-Host "Gateway health:   http://localhost:8080/actuator/health"
Write-Host "Frontend: open frontend/index.html using VS Code Live Server."
Write-Host ""
Write-Host "Keep all service windows open. If any window exits, inspect its FIRST ERROR."
Write-Host "This script generated a new JWT secret for this run. Restart the whole stack with this script if you close the Auth or Gateway windows."
Read-Host "Press Enter to close this launcher (service windows remain open)"
