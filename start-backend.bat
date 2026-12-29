@echo off
cd /d "%~dp0"
echo Starting backend on http://127.0.0.1:8080 ...
java -jar his-server\target\his-server-1.0.0.jar --spring.profiles.active=local
pause
