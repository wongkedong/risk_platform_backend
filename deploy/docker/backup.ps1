[CmdletBinding()]
param(
    [string]$BackupPath = '',
    [string]$EnvFile = (Join-Path $PSScriptRoot '.env'),
    [string]$ComposeFile = (Join-Path $PSScriptRoot 'docker-compose.yml'),
    [int]$TimeoutSec = 60
)

$ErrorActionPreference = 'Stop'
try {
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    $OutputEncoding = [System.Text.Encoding]::UTF8
} catch {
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
    if (Test-Path Env:$Name) {
        $envValue = [Environment]::GetEnvironmentVariable($Name)
        if ($null -ne $envValue -and $envValue -ne '') {
            return $envValue
        }
    }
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

if (-not (Test-Path Env:PSNativeCommandUseErrorActionPreference)) {
    try { $PSNativeCommandUseErrorActionPreference = $false } catch { }
}

$ComposeFile = Resolve-ExistingPath -Path $ComposeFile -Label 'Compose file'
if (-not (Test-Path -LiteralPath $EnvFile)) {
    $fallbackEnv = Join-Path $PSScriptRoot '.env.example'
    if (Test-Path -LiteralPath $fallbackEnv) {
        $EnvFile = $fallbackEnv
    } else {
        throw "Env file not found: $EnvFile"
    }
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

$dbName = Get-EnvValue -Name 'MYSQL_DATABASE' -DefaultValue 'cebrisk'
if ($dbName -notmatch '^[A-Za-z0-9_]+$') {
    throw "Unsafe MYSQL_DATABASE value: $dbName"
}
$dbPassword = Get-EnvValue -Name 'DB_PASSWORD' -DefaultValue 'demo'
$chDatabase = Get-EnvValue -Name 'CLICKHOUSE_DB' -DefaultValue 'chdb'
if ($chDatabase -notmatch '^[A-Za-z0-9_]+$') {
    throw "Unsafe CLICKHOUSE_DB value: $chDatabase"
}

$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
if ([string]::IsNullOrWhiteSpace($BackupPath)) {
    $targetDir = Join-Path $PSScriptRoot (Join-Path 'backups' $timestamp)
} else {
    if ([System.IO.Path]::IsPathRooted($BackupPath)) {
        $targetDir = $BackupPath
    } else {
        $targetDir = Join-Path (Get-Location).Path $BackupPath
    }
}
if (-not (Test-Path -LiteralPath $targetDir)) {
    New-Item -ItemType Directory -Path $targetDir -Force | Out-Null
}
$targetDir = (Resolve-Path -LiteralPath $targetDir).Path

$composeArgs = @('compose', '-f', $ComposeFile, '--env-file', $EnvFile)
$mysqlIdResult = Invoke-Docker -Arguments ($composeArgs + @('ps', '-q', 'mysql')) -AllowFailure
$mysqlId = (($mysqlIdResult.Output | Where-Object { $_ }) | Select-Object -First 1)
if ($mysqlIdResult.ExitCode -ne 0 -or [string]::IsNullOrWhiteSpace($mysqlId)) {
    throw 'MySQL container is not running. Start the stack with docker compose up -d first.'
}
$mysqlId = "$mysqlId".Trim()

$mysqlFile = Join-Path $targetDir ("{0}-mysql-{1}.sql" -f $dbName, $timestamp)
$containerDump = "/tmp/risk-platform-mysql-$timestamp.sql"
$dumpCommand = "mysqldump -uroot --single-transaction --routines --triggers --events --default-character-set=utf8mb4 --databases $dbName > $containerDump"
$execResult = Invoke-Docker -Arguments @('exec', '-e', "MYSQL_PWD=$dbPassword", $mysqlId, 'sh', '-c', $dumpCommand)
Invoke-Docker -Arguments @('cp', ("{0}:{1}" -f $mysqlId, $containerDump), $mysqlFile) | Out-Null
Invoke-Docker -Arguments @('exec', $mysqlId, 'rm', '-f', $containerDump) -AllowFailure | Out-Null

if (-not (Test-Path -LiteralPath $mysqlFile)) {
    throw "MySQL backup file was not created: $mysqlFile"
}
$mysqlSize = (Get-Item -LiteralPath $mysqlFile).Length
if ($mysqlSize -le 0) {
    throw "MySQL backup file is empty: $mysqlFile"
}

$clickhouseIdResult = Invoke-Docker -Arguments ($composeArgs + @('ps', '-q', 'clickhouse')) -AllowFailure
$clickhouseId = (($clickhouseIdResult.Output | Where-Object { $_ }) | Select-Object -First 1)
$clickhouseSchemaFile = Join-Path $targetDir ("{0}-clickhouse-schema.sql" -f $chDatabase)
$clickhouseRowCountsFile = Join-Path $targetDir 'clickhouse-row-counts.tsv'
$clickhouseTables = @()
$clickhouseSkipped = $true

if ($clickhouseIdResult.ExitCode -eq 0 -and -not [string]::IsNullOrWhiteSpace($clickhouseId)) {
    $clickhouseId = "$clickhouseId".Trim()
    $clickhouseSkipped = $false
    $tablesResult = Invoke-Docker -Arguments @('exec', $clickhouseId, 'clickhouse-client', '--query', "SHOW TABLES FROM $chDatabase")
    $clickhouseTables = @($tablesResult.Output | ForEach-Object { "$_".Trim() } | Where-Object { $_ })
    $schemaBuilder = New-Object System.Collections.Generic.List[string]
    $schemaBuilder.Add("-- ClickHouse schema backup for database $chDatabase at $timestamp")
    $rowCountBuilder = New-Object System.Collections.Generic.List[string]
    $rowCountBuilder.Add("# table`trows")
    foreach ($table in $clickhouseTables) {
        if ($table -notmatch '^[A-Za-z0-9_]+$') {
            continue
        }
        $createResult = Invoke-Docker -Arguments @('exec', $clickhouseId, 'clickhouse-client', '--query', "SHOW CREATE TABLE $chDatabase.$table FORMAT TSVRaw")
        $ddl = ($createResult.Output | ForEach-Object { "$_" }) -join [Environment]::NewLine
        $schemaBuilder.Add('')
        $schemaBuilder.Add("-- Table: $table")
        $schemaBuilder.Add($ddl.Trim())
        $schemaBuilder.Add(';')
        $countResult = Invoke-Docker -Arguments @('exec', $clickhouseId, 'clickhouse-client', '--query', "SELECT count() FROM $chDatabase.$table")
        $rowCount = (($countResult.Output | Where-Object { $_ }) | Select-Object -First 1)
        $rowCountBuilder.Add(("{0}`t{1}" -f $table, "$rowCount".Trim()))
    }
    [System.IO.File]::WriteAllText($clickhouseSchemaFile, ($schemaBuilder -join [Environment]::NewLine) + [Environment]::NewLine, (New-Object System.Text.UTF8Encoding($false)))
    [System.IO.File]::WriteAllText($clickhouseRowCountsFile, ($rowCountBuilder -join [Environment]::NewLine) + [Environment]::NewLine, (New-Object System.Text.UTF8Encoding($false)))
}

$manifest = [ordered]@{
    createdAt = (Get-Date).ToString('o')
    mysqlDatabase = $dbName
    mysqlFile = [System.IO.Path]::GetFileName($mysqlFile)
    mysqlSizeBytes = $mysqlSize
    clickhouseDatabase = $chDatabase
    clickhouseSkipped = $clickhouseSkipped
    clickhouseSchemaFile = if ($clickhouseSkipped) { $null } else { [System.IO.Path]::GetFileName($clickhouseSchemaFile) }
    clickhouseRowCountsFile = if ($clickhouseSkipped) { $null } else { [System.IO.Path]::GetFileName($clickhouseRowCountsFile) }
    clickhouseTableCount = $clickhouseTables.Count
}
$manifestFile = Join-Path $targetDir 'backup-manifest.json'
[System.IO.File]::WriteAllText($manifestFile, ($manifest | ConvertTo-Json -Depth 4), (New-Object System.Text.UTF8Encoding($false)))

Write-Host "[OK] Backup completed: $targetDir"
Write-Host ("[OK] MySQL backup: {0} ({1} bytes)" -f $mysqlFile, $mysqlSize)
if ($clickhouseSkipped) {
    Write-Host '[WARN] ClickHouse container is not running; schema snapshot skipped.'
} else {
    Write-Host ("[OK] ClickHouse schema snapshot: {0} ({1} tables)" -f $clickhouseSchemaFile, $clickhouseTables.Count)
}
Write-Host "[OK] Manifest: $manifestFile"
