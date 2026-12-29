@echo off
echo ========================================
echo Restarting SSO Demo Applications...
echo ========================================
echo.

echo Step 1: Stopping all applications...
call "%~dp0stop-all.bat"
if errorlevel 1 exit /b 1

echo.
echo Step 2: Starting applications...
call "%~dp0start-all.bat"
exit /b %errorlevel%
