@echo off
echo ========================================
echo Starting SSO Demo Applications...
echo ========================================
echo.
echo [1/3] Starting App A (Port 10000)...
start "" /D "%~dp0..\backend\app-a" cmd /k "mvn spring-boot:run" || exit /b 1

echo [2/3] Starting App B (Port 20000)...
start "" /D "%~dp0..\backend\app-b" cmd /k "mvn spring-boot:run" || exit /b 1

echo [3/3] Waiting for applications to start...
echo.
echo ========================================
echo Applications are starting...
echo ========================================
echo.
echo App A: http://appa.tbk.com/ or http://localhost:10000/
echo App B: http://appb.tbk.com/ or http://localhost:20000/
echo.
echo Wait 30-60 seconds for the applications to fully start.
echo.
pause
exit /b 0
