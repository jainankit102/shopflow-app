@echo off
setlocal enabledelayedexpansion

:: =================================================================
:: UPDATE THESE PORTS TO MATCH YOUR 6 SERVICES
:: =================================================================
set PORTS=8761 8081 8082 8083 8084 8085 8080

echo Stopping all microservices...

for %%P in (%PORTS%) do (
    set FOUND=0
    for /f "tokens=5" %%A in ('netstat -aon ^| findstr ":%%P " ^| findstr "LISTENING"') do (
        set FOUND=1
        echo [Port %%P] Stopping PID %%A...
        taskkill /PID %%A /F >nul 2>&1
    )
    if "!FOUND!"=="0" (
        echo [Port %%P] Not running.
    )
)

echo.
echo [DONE] All services stopped.
