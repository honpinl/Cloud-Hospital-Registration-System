@echo off
cd /d "%~dp0"
set "MYSQL="
if exist "%~dp0..\..\HIS-MySQL\mysql-8.0.27-winx64\bin\mysql.exe" set "MYSQL=%~dp0..\..\HIS-MySQL\mysql-8.0.27-winx64\bin\mysql.exe"
if not defined MYSQL if exist "%~dp0..\mysql\mysql-8.0.27-winx64\bin\mysql.exe" set "MYSQL=%~dp0..\mysql\mysql-8.0.27-winx64\bin\mysql.exe"
if not defined MYSQL if exist "%~dp0..\tools\mysql-8.0.27-winx64\bin\mysql.exe" set "MYSQL=%~dp0..\tools\mysql-8.0.27-winx64\bin\mysql.exe"
if not defined MYSQL (
  echo MySQL client not found. Install/extract MySQL 8.0.27 to ..\..\HIS-MySQL\mysql-8.0.27-winx64 or ..\tools\mysql-8.0.27-winx64.
  if /i not "%~1"=="--no-pause" pause
  exit /b 1
)
echo Resetting his_cloud database (schema + seed data)...
"%MYSQL%" --default-character-set=utf8mb4 -u root -p123456 -h 127.0.0.1 -P 3306 < his-server\src\main\resources\db\schema.sql
if errorlevel 1 (
  echo Failed to import schema.sql. Make sure MySQL is running first: ..\start-mysql.bat
  if /i not "%~1"=="--no-pause" pause
  exit /b 1
)
"%MYSQL%" --default-character-set=utf8mb4 -u root -p123456 -h 127.0.0.1 -P 3306 < his-server\src\main\resources\db\data.sql
if errorlevel 1 (
  echo Failed to import data.sql.
  if /i not "%~1"=="--no-pause" pause
  exit /b 1
)
echo Done. Make sure MySQL is running first (..\start-mysql.bat).
if /i not "%~1"=="--no-pause" pause
