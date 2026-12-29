@echo off
setlocal
call "%~dp0stop-app-a.bat"
set "result=%errorlevel%"
call "%~dp0stop-app-b.bat"
if errorlevel 1 exit /b 1
exit /b %result%
