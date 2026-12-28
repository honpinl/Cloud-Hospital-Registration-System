@echo off
cd /d "%~dp0"
set "MYSQL=%~dp0..\tools\mysql-8.0.27-winx64\bin\mysql.exe"
echo Resetting his_cloud database (schema + seed data)...
"%MYSQL%" --default-character-set=utf8mb4 -u root -p123456 -h 127.0.0.1 -P 3306 < his-server\src\main\resources\db\schema.sql
"%MYSQL%" --default-character-set=utf8mb4 -u root -p123456 -h 127.0.0.1 -P 3306 < his-server\src\main\resources\db\data.sql
echo Done. Make sure MySQL is running first (..\start-mysql.bat).
pause
