@echo off
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0stop-app.ps1" A
exit /b %errorlevel%
