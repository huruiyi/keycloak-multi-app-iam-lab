@echo off
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0stop-app.ps1" B
exit /b %errorlevel%
