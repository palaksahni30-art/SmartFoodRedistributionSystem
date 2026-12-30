# Run Smart Food Redistribution Network Java Backend
Set-Location $PSScriptRoot

Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "   Smart Food Redistribution Network - Java Backend" -ForegroundColor Cyan
Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "Compiling Java backend..." -ForegroundColor Yellow

if (-not (Test-Path "bin")) {
    New-Item -ItemType Directory -Path "bin" | Out-Null
}

$files = (Get-ChildItem -Path "src" -Filter "*.java" -Recurse).FullName
javac -encoding UTF-8 -cp "lib/gson.jar" -d bin $files

if ($LASTEXITCODE -ne 0) {
    Write-Host "`n[ERROR] Compilation failed!" -ForegroundColor Red
    exit 1
}

Write-Host "Compilation successful!" -ForegroundColor Green
Write-Host "Starting Java HTTP Server on http://127.0.0.1:8080 ..." -ForegroundColor Cyan
Write-Host "Serving unchanged frontend from ../web" -ForegroundColor Gray
Write-Host "Press Ctrl+C to stop.`n" -ForegroundColor DarkGray

java -cp "bin;lib/gson.jar" com.smartfood.Main 8080
