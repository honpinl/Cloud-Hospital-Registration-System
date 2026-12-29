@echo off
cd /d "%~dp0"
set "NOPAUSE="
if /i "%~1"=="--no-pause" set "NOPAUSE=1"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\update-db.ps1"
set "RC=%ERRORLEVEL%"
if not defined NOPAUSE pause
exit /b %RC%
