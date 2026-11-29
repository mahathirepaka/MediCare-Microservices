# Stops Java processes started for this local demo. This also stops other Java apps.
Write-Warning "This stops ALL running java.exe processes, not only MediCare."
$answer = Read-Host "Continue? (y/N)"
if ($answer -match '^(y|yes)$') {
    Get-Process java,javaw -ErrorAction SilentlyContinue | Stop-Process -Force
    Write-Host "Java processes stopped."
}
