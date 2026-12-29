$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
trap {
    Write-Host "ERROR: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$Root = Split-Path -Parent $ScriptDir
$MigrationsDir = Join-Path $Root 'db\migrations'

$DbHost = '127.0.0.1'
if ($env:HIS_DB_HOST) { $DbHost = $env:HIS_DB_HOST }
$DbPort = '3306'
if ($env:HIS_DB_PORT) { $DbPort = $env:HIS_DB_PORT }
$DbName = 'his_cloud'
if ($env:HIS_DB_NAME) { $DbName = $env:HIS_DB_NAME }
$DbUser = 'root'
if ($env:HIS_DB_USER) { $DbUser = $env:HIS_DB_USER }
$DbPassword = '123456'
if ($env:HIS_DB_PASSWORD) { $DbPassword = $env:HIS_DB_PASSWORD }

function Find-MysqlClient {
    $candidates = @()
    if ($env:HIS_MYSQL) { $candidates += $env:HIS_MYSQL }
    $candidates += @(
        (Join-Path $Root '..\..\HIS-MySQL\mysql-8.0.27-winx64\bin\mysql.exe'),
        (Join-Path $Root '..\mysql\mysql-8.0.27-winx64\bin\mysql.exe'),
        (Join-Path $Root '..\tools\mysql-8.0.27-winx64\bin\mysql.exe'),
        (Join-Path $Root '..\..\tools\mysql-8.0.27-winx64\bin\mysql.exe')
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    throw "mysql.exe not found. Set HIS_MYSQL or install MySQL 8.0.27 at ..\..\HIS-MySQL or ..\tools."
}

$Mysql = Find-MysqlClient
Write-Host "MySQL client: $Mysql"

function Invoke-Mysql {
    param(
        [Parameter(Mandatory = $true)][string]$SqlText,
        [switch]$NoDatabase
    )
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $Mysql
    $argLine = "--default-character-set=utf8mb4 -u $DbUser -p$DbPassword -h $DbHost -P $DbPort -N -B"
    if (-not $NoDatabase) { $argLine += " $DbName" }
    $psi.Arguments = $argLine
    $psi.UseShellExecute = $false
    $psi.RedirectStandardInput = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true
    $psi.StandardOutputEncoding = [System.Text.Encoding]::UTF8
    $psi.StandardErrorEncoding = [System.Text.Encoding]::UTF8

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $psi
    [void]$process.Start()
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($SqlText)
    $process.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length)
    $process.StandardInput.BaseStream.Flush()
    $process.StandardInput.Close()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()

    $errorText = ($stderr -split "`r?`n" | Where-Object { $_ -and ($_ -notmatch 'Using a password on the command line') }) -join "`n"
    return [pscustomobject]@{
        ExitCode = $process.ExitCode
        Output   = $stdout
        Error    = $errorText
    }
}

# 1. connectivity / database existence check
$ping = Invoke-Mysql -SqlText "SELECT 1;" -NoDatabase
if ($ping.ExitCode -ne 0) {
    throw "Cannot connect to MySQL at ${DbHost}:${DbPort}. Start MySQL first (start-mysql.bat). $($ping.Error)"
}
$dbCheck = Invoke-Mysql -SqlText "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='$DbName';" -NoDatabase
if ($dbCheck.ExitCode -ne 0 -or -not ($dbCheck.Output.Trim())) {
    throw "Database '$DbName' not found. Run init-db.bat first, or set HIS_DB_NAME."
}

# 2. ensure migration table exists
$createTable = @"
CREATE TABLE IF NOT EXISTS schema_migration (
    version       VARCHAR(80)  NOT NULL,
    description   VARCHAR(200) NULL,
    checksum      CHAR(64)     NULL,
    applied_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (version)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = 'Incremental database migration history';
"@
$r = Invoke-Mysql -SqlText $createTable
if ($r.ExitCode -ne 0) { throw "Failed to create schema_migration table: $($r.Error)" }

# 3. load applied versions
$applied = @{}
$r = Invoke-Mysql -SqlText "SELECT version FROM schema_migration ORDER BY version;"
if ($r.ExitCode -ne 0) { throw "Failed to read schema_migration: $($r.Error)" }
foreach ($line in ($r.Output -split "`r?`n")) {
    $v = $line.Trim()
    if ($v) { $applied[$v] = $true }
}
Write-Host "Database: $DbName @ ${DbHost}:${DbPort}; already applied: $($applied.Count)"

if (-not (Test-Path -LiteralPath $MigrationsDir)) {
    Write-Host "No migrations directory found: $MigrationsDir"
    exit 0
}

$appliedCount = 0
$skippedCount = 0
$files = Get-ChildItem -LiteralPath $MigrationsDir -Filter '*.sql' -File | Sort-Object Name
foreach ($file in $files) {
    $version = $file.BaseName
    if ($applied.ContainsKey($version)) {
        Write-Host "[SKIP] $version"
        $skippedCount++
        continue
    }
    $sqlText = [System.IO.File]::ReadAllText($file.FullName, [System.Text.Encoding]::UTF8)
    $checksum = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    $versionSql = $version.Replace("'", "''")
    $checksumSql = $checksum.Replace("'", "''")
    $fullSql = "SET NAMES utf8mb4;`nSTART TRANSACTION;`n" + $sqlText +
               "`nINSERT INTO schema_migration (version, description, checksum) VALUES ('" + $versionSql + "', '" + $versionSql + "', '" + $checksumSql + "');`nCOMMIT;`n"
    $exec = Invoke-Mysql -SqlText $fullSql
    if ($exec.ExitCode -ne 0) {
        throw "Migration '$version' failed: $($exec.Error)"
    }
    Write-Host "[APPLIED] $version"
    $appliedCount++
}

Write-Host "Migration complete: applied=$appliedCount, skipped=$skippedCount"
exit 0
