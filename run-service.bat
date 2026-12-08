@echo off
cd /d "%~dp0"
if errorlevel 1 exit /b 1
mvn -T 3 spring-boot:run -pl discovery-service,catalog-service,inventory-service
:: mvn -T 2 spring-boot:run -pl catalog-service,inventory-service