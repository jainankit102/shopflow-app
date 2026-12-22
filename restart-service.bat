@echo off
setlocal enabledelayedexpansion

if "%~1"=="" (
    echo Usage: restart.bat ^<port^>
    echo Example: restart.bat 8082
    exit /b 1
)

set PORT=%~1

:: =================================================================
:: UPDATE THESE PORTS TO MATCH YOUR SERVICES
:: =================================================================
if "%PORT%"=="8761" set SERVICE=discovery-service
if "%PORT%"=="8080" set SERVICE=api-gateway
if "%PORT%"=="8081" set SERVICE=catalog-service
if "%PORT%"=="8082" set SERVICE=inventory-service
if "%PORT%"=="8083" set SERVICE=order-service
if "%PORT%"=="8084" set SERVICE=payment-service
if "%PORT%"=="8085" set SERVICE=notification-service

if not defined SERVICE (
    echo [ERROR] No service mapped to port %PORT%. Update the port list in restart.bat.
    exit /b 1
)

echo Finding process running on port %PORT% (%SERVICE%)...

set PID_FOUND=0
for /f "tokens=5" %%a in ('netstat -aon ^| findstr ":%PORT% " ^| findstr "LISTENING"') do (
    set PID_FOUND=1
    echo Stopping PID %%a...
    taskkill /PID %%a /F >nul 2>&1
)

if "%PID_FOUND%"=="0" (
    echo No active process found on port %PORT%. Starting fresh...
)

:: Brief pause to ensure Windows releases the port socket
timeout /t 2 /nobreak >nul

mkdir logs 2>nul
echo Starting %SERVICE% in background...
start /B mvn spring-boot:run -pl %SERVICE% > logs\%SERVICE%1.log 2>&1

echo [DONE] %SERVICE% is restarting! Check logs\%SERVICE%1.log for output.
