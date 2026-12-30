[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$BackupPath,
    [string]$EnvFile = (Join-Path $PSScriptRoot '.env'),
    [string]$ComposeFile = (Join-Path $PSScriptRoot 'docker-compose.yml'),
    [string]$AppUrl = 'http://localhost:18080',
    [int]$HealthTimeoutSec = 90,
    [switch]$SkipClickHouse,
    [switch]$SkipHealthCheck
)

$ErrorActionPreference = 'Stop'
try {
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    $OutputEncoding = [System.Text.Encoding]::UTF8
} catch {
}

if (-not (Test-Path Env:PSNativeCommandUseErrorActionPreference)) {
    try { $PSNativeCommandUseErrorActionPreference = $false } catch { }
}

function Resolve-ExistingPath {
    param([string]$Path, [string]$Label)
    if ([string]::IsNullOrWhiteSpace($Path) -or -not (Test-Path -LiteralPath $Path)) {
        throw "$Label not found: $Path"
    }
    return (Resolve-Path -LiteralPath $Path).Path
}

function Get-EnvValue {
    param([string]$Name, [string]$DefaultValue = '')
    if ($script:EnvValues.ContainsKey($Name)) {
        $fileValue = $script:EnvValues[$Name]
        if ($null -ne $fileValue -and $fileValue -ne '') {
            return $fileValue
        }
    }
    return $DefaultValue
}

function Invoke-Docker {
    param([string[]]$Arguments, [switch]$AllowFailure)
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $output = & docker @Arguments 2>&1
        $code = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previous
    }
    if ($code -ne 0 -and -not $AllowFailure) {
        throw ("docker {0} failed (exit {1}): {2}" -f ($Arguments -join ' '), $code, ($output -join [Environment]::NewLine))
    }
    return [pscustomobject]@{ ExitCode = $code; Output = $output }
}

$BackupPath = Resolve-ExistingPath -Path $BackupPath -Label 'Backup directory'
if (-not (Test-Path -LiteralPath $BackupPath -PathType Container)) {
    throw "BackupPath must be a directory: $BackupPath"
}
$ComposeFile = Resolve-ExistingPath -Path $ComposeFile -Label 'Compose file'
if (-not (Test-Path -LiteralPath $EnvFile)) {
    $fallbackEnv = Join-Path $PSScriptRoot '.env.example'
    if (Test-Path -LiteralPath $fallbackEnv) { $EnvFile = $fallbackEnv } else { throw "Env file not found: $EnvFile" }
}
$EnvFile = Resolve-ExistingPath -Path $EnvFile -Label 'Env file'

$script:EnvValues = @{}
foreach ($line in (Get-Content -LiteralPath $EnvFile -ErrorAction SilentlyContinue)) {
    if ($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$') {
        $value = $Matches[2].Trim()
        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $script:EnvValues[$Matches[1]] = $value
    }
}

$manifest = $null
$manifestPath = Join-Path $BackupPath 'backup-manifest.json'
if (Test-Path -LiteralPath $manifestPath) {
    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
}

$mysqlFileName = $null
$clickhouseSchemaName = $null
if ($null -ne $manifest) {
    if ($manifest.mysqlFile) { $mysqlFileName = "$($manifest.mysqlFile)" }
    if ($manifest.clickhouseSchemaFile) { $clickhouseSchemaName = "$($manifest.clickhouseSchemaFile)" }
}
if ([string]::IsNullOrWhiteSpace($mysqlFileName)) {
    $candidate = Get-ChildItem -LiteralPath $BackupPath -Filter '*-mysql-*.sql' -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($null -eq $candidate) {
        throw "No MySQL backup file found in $BackupPath"
    }
    $mysqlFileName = $candidate.Name
}
if ([string]::IsNullOrWhiteSpace($clickhouseSchemaName)) {
    $candidate = Get-ChildItem -LiteralPath $BackupPath -Filter '*-clickhouse-schema.sql' -File | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($null -ne $candidate) { $clickhouseSchemaName = $candidate.Name }
}

$mysqlSource = Join-Path $BackupPath $mysqlFileName
if (-not (Test-Path -LiteralPath $mysqlSource)) { throw "MySQL backup file missing: $mysqlSource" }
if ((Get-Item -LiteralPath $mysqlSource).Length -le 0) { throw "MySQL backup file is empty: $mysqlSource" }

$dbName = if ($null -ne $manifest -and $manifest.mysqlDatabase) { "$($manifest.mysqlDatabase)" } else { Get-EnvValue -Name 'MYSQL_DATABASE' -DefaultValue 'cebrisk' }
if ($dbName -notmatch '^[A-Za-z0-9_]+$') { throw "Unsafe MYSQL_DATABASE value: $dbName" }
$dbPassword = Get-EnvValue -Name 'DB_PASSWORD' -DefaultValue 'demo'
$chDatabase = if ($null -ne $manifest -and $manifest.clickhouseDatabase) { "$($manifest.clickhouseDatabase)" } else { Get-EnvValue -Name 'CLICKHOUSE_DB' -DefaultValue 'chdb' }
if ($chDatabase -notmatch '^[A-Za-z0-9_]+$') { throw "Unsafe CLICKHOUSE_DB value: $chDatabase" }

$composeArgs = @('compose', '-f', $ComposeFile, '--env-file', $EnvFile)
$mysqlIdResult = Invoke-Docker -Arguments ($composeArgs + @('ps', '-q', 'mysql')) -AllowFailure
$mysqlId = (($mysqlIdResult.Output | Where-Object { $_ }) | Select-Object -First 1)
if ($mysqlIdResult.ExitCode -ne 0 -or [string]::IsNullOrWhiteSpace($mysqlId)) {
    throw 'MySQL container is not running. Start the stack with docker compose up -d first.'
}
$mysqlId = "$mysqlId".Trim()

Write-Host "[1/3] Restoring MySQL database '$dbName' from $mysqlSource ..."
$stamp = Get-Date -Format 'yyyyMMddHHmmss'
$containerRestore = "/tmp/risk-platform-restore-$stamp.sql"
Invoke-Docker -Arguments @('cp', $mysqlSource, ("{0}:{1}" -f $mysqlId, $containerRestore)) | Out-Null
$restoreResult = Invoke-Docker -Arguments @('exec', '-e', "MYSQL_PWD=$dbPassword", $mysqlId, 'sh', '-c', "mysql -uroot --default-character-set=utf8mb4 $dbName < $containerRestore")
Invoke-Docker -Arguments @('exec', $mysqlId, 'rm', '-f', $containerRestore) -AllowFailure | Out-Null
$verifyResult = Invoke-Docker -Arguments @('exec', '-e', "MYSQL_PWD=$dbPassword", $mysqlId, 'mysql', '-uroot', '-N', '-B', $dbName, '-e', 'SELECT 1')
if ($verifyResult.ExitCode -ne 0) {
    throw 'MySQL restore verification query failed.'
}
Write-Host '[OK] MySQL restore completed and verified (SELECT 1).'

$clickhouseSchema = if ([string]::IsNullOrWhiteSpace($clickhouseSchemaName)) { $null } else { Join-Path $BackupPath $clickhouseSchemaName }
if (-not $SkipClickHouse -and $null -ne $clickhouseSchema -and (Test-Path -LiteralPath $clickhouseSchema) -and (Get-Item -LiteralPath $clickhouseSchema).Length -gt 0) {
    $clickhouseIdResult = Invoke-Docker -Arguments ($composeArgs + @('ps', '-q', 'clickhouse')) -AllowFailure
    $clickhouseId = (($clickhouseIdResult.Output | Where-Object { $_ }) | Select-Object -First 1)
    if ($clickhouseIdResult.ExitCode -eq 0 -and -not [string]::IsNullOrWhiteSpace($clickhouseId)) {
        $clickhouseId = "$clickhouseId".Trim()
        Write-Host "[2/3] Restoring ClickHouse schema for '$chDatabase' ..."
        $containerSchema = "/tmp/risk-platform-ch-schema-$stamp.sql"
        Invoke-Docker -Arguments @('cp', $clickhouseSchema, ("{0}:{1}" -f $clickhouseId, $containerSchema)) | Out-Null
        $chRestore = Invoke-Docker -Arguments @('exec', $clickhouseId, 'sh', '-c', "clickhouse-client --multiquery < $containerSchema") -AllowFailure
        Invoke-Docker -Arguments @('exec', $clickhouseId, 'rm', '-f', $containerSchema) -AllowFailure | Out-Null
        if ($chRestore.ExitCode -ne 0) {
            throw ("ClickHouse schema restore failed (existing tables may conflict): {0}" -f ($chRestore.Output -join ' '))
        }
        Write-Host '[OK] ClickHouse schema restore completed.'
    } else {
        Write-Host '[WARN] ClickHouse container is not running; schema restore skipped.'
    }
} else {
    Write-Host '[2/3] ClickHouse schema restore skipped.'
}

if ($SkipHealthCheck) {
    Write-Host '[3/3] Health check skipped by -SkipHealthCheck.'
} else {
    Write-Host "[3/3] Waiting for backend health at $AppUrl/actuator/health ..."
    $deadline = (Get-Date).AddSeconds($HealthTimeoutSec)
    $healthy = $false
    $lastDetail = ''
    while ((Get-Date) -lt $deadline) {
        try {
            $params = @{ Uri = ($AppUrl.TrimEnd('/') + '/actuator/health'); Method = 'GET'; TimeoutSec = 5; ErrorAction = 'Stop' }
            if ($PSVersionTable.PSVersion.Major -lt 6) { $params['UseBasicParsing'] = $true }
            $response = Invoke-WebRequest @params
            $content = $response.Content
            if ($response.StatusCode -eq 200 -and $content -match '"status"\s*:\s*"UP"') {
                $healthy = $true
                break
            }
            $lastDetail = "HTTP $($response.StatusCode)"
        } catch {
            $lastDetail = $_.Exception.Message
        }
        Start-Sleep -Seconds 3
    }
    if (-not $healthy) {
        throw "Health check failed within $HealthTimeoutSec seconds: $lastDetail"
    }
    Write-Host '[OK] Backend health check passed (status=UP).'
}

Write-Host "[OK] Restore completed from $BackupPath"
