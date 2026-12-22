@REM  @echo off
@REM  cd /d "%~dp0"
@REM  if errorlevel 1 exit /b 1
@REM  mvn -T 5 spring-boot:run -pl discovery-service,catalog-service,inventory-service,payment-service,notification-service
@REM  :: mvn -T 2 spring-boot:run -pl catalog-service,inventory-service

@echo off
mkdir logs 2>nul

start /B mvn spring-boot:run -pl discovery-service > logs\discovery.log 2>&1
start /B mvn spring-boot:run -pl catalog-service > logs\catalog.log 2>&1
start /B mvn spring-boot:run -pl inventory-service > logs\inventory.log 2>&1
start /B mvn spring-boot:run -pl order-service > logs\order.log 2>&1
start /B mvn spring-boot:run -pl payment-service > logs\payment.log 2>&1
start /B mvn spring-boot:run -pl notification-service > logs\notification.log 2>&1
start /B mvn spring-boot:run -pl api-gateway > logs\gateway.log 2>&1

echo All 6 services started! Check the 'logs' folder to view live logs.