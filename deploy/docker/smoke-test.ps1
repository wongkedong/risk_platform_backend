[CmdletBinding()]
param(
    [string]$PortalUrl = 'http://localhost:8080',
    [string]$AppUrl = 'http://localhost:18080',
    [string]$Username = 'padmin',
    [string]$Password = 'Admin@12345',
    [string]$ModelCode = 'DEMO_INDICATOR_LIST',
    [int]$TimeoutSec = 30
)

$ErrorActionPreference = 'Stop'
try {
    [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
    $OutputEncoding = [System.Text.Encoding]::UTF8
} catch {
}
$script:Results = New-Object System.Collections.Generic.List[object]
$script:TotalWatch = [System.Diagnostics.Stopwatch]::StartNew()

function Add-Result {
    param(
        [string]$Name,
        [bool]$Passed,
        [double]$ElapsedMs,
        [string]$Detail = ''
    )
    $prefix = if ($Passed) { '[PASS]' } else { '[FAIL]' }
    $line = '{0} {1} ({2} ms)' -f $prefix, $Name, $ElapsedMs
    if ($Detail) {
        $line = $line + ' - ' + $Detail
    }
    Write-Host $line
    $script:Results.Add([pscustomobject]@{
        Name = $Name
        Passed = $Passed
        ElapsedMs = $ElapsedMs
        Detail = $Detail
    }) | Out-Null
}

function Invoke-SmokeApi {
    param(
        [string]$BaseUrl,
        [string]$Method = 'GET',
        [string]$Path,
        [object]$Body = $null,
        [string]$Token = ''
    )
    $uri = $BaseUrl.TrimEnd('/') + $Path
    $headers = @{ Accept = 'application/json' }
    if ($Token) {
        $headers['Authorization'] = 'Bearer ' + $Token
    }
    $params = @{
        Uri = $uri
        Method = $Method
        Headers = $headers
        TimeoutSec = $TimeoutSec
        ErrorAction = 'Stop'
    }
    if ($PSVersionTable.PSVersion.Major -lt 6) {
        $params['UseBasicParsing'] = $true
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 8 -Compress
        $params['ContentType'] = 'application/json; charset=utf-8'
        if ($PSVersionTable.PSVersion.Major -ge 6) {
            $params['Body'] = $json
        } else {
            $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes($json)
        }
    }

    $watch = [System.Diagnostics.Stopwatch]::StartNew()
    $statusCode = 0
    $content = ''
    $ok = $false
    try {
        $response = Invoke-WebRequest @params
        $statusCode = [int]$response.StatusCode
        $content = $response.Content
        try {
            if ($response.PSObject.Properties['RawContentStream'] -and $null -ne $response.RawContentStream) {
                $stream = $response.RawContentStream
                if ($stream.CanSeek) { $stream.Position = 0 }
                $memory = New-Object System.IO.MemoryStream
                $stream.CopyTo($memory)
                $content = [System.Text.Encoding]::UTF8.GetString($memory.ToArray())
            }
        } catch {
            $content = $response.Content
        }
        $ok = $true
    } catch {
        $ex = $_.Exception
        if ($null -ne $ex.Response) {
            try { $statusCode = [int]$ex.Response.StatusCode } catch { $statusCode = 0 }
            try {
                if ($ex.Response.GetType().FullName -like '*HttpWebResponse*') {
                    $stream = $ex.Response.GetResponseStream()
                    if ($null -ne $stream) {
                        $reader = New-Object System.IO.StreamReader($stream)
                        $content = $reader.ReadToEnd()
                        $reader.Close()
                    }
                } else {
                    $content = $ex.Message
                }
            } catch {
                $content = $ex.Message
            }
        } else {
            $content = $ex.Message
        }
    }
    $watch.Stop()

    $jsonData = $null
    if ($content) {
        try { $jsonData = $content | ConvertFrom-Json } catch { $jsonData = $null }
    }
    return [pscustomobject]@{
        StatusCode = $statusCode
        Content = $content
        Json = $jsonData
        Ok = $ok
        ElapsedMs = [math]::Round($watch.Elapsed.TotalMilliseconds, 1)
    }
}

function Get-DemoCaptchaCode {
    param([string]$CaptchaId)
    if ($env:SMOKE_CAPTCHA_CODE) {
        return $env:SMOKE_CAPTCHA_CODE.Trim()
    }
    $composeFile = Join-Path $PSScriptRoot 'docker-compose.yml'
    $envFile = Join-Path $PSScriptRoot '.env'
    $dbPassword = 'demo'
    if (-not [string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
        $dbPassword = $env:DB_PASSWORD
    } elseif (Test-Path -LiteralPath $envFile) {
        foreach ($line in (Get-Content -LiteralPath $envFile -ErrorAction SilentlyContinue)) {
            if ($line -match '^\s*DB_PASSWORD\s*=\s*(.*)$' -and $Matches[1].Trim()) {
                $dbPassword = $Matches[1].Trim()
            }
        }
    }

    $containerId = ''
    try {
        $dockerArgs = @('compose', '-f', $composeFile)
        if (Test-Path -LiteralPath $envFile) {
            $dockerArgs += @('--env-file', $envFile)
        }
        $dockerArgs += @('ps', '-q', 'mysql')
        $ids = & docker @dockerArgs 2>$null
        if ($LASTEXITCODE -eq 0 -and $ids) {
            $containerId = ($ids | Select-Object -First 1).ToString().Trim()
        }
    } catch {
        $containerId = ''
    }
    if (-not $containerId) {
        try {
            $ids = & docker ps --filter 'label=com.docker.compose.service=mysql' --format '{{.ID}}' 2>$null
            if ($LASTEXITCODE -eq 0 -and $ids) {
                $containerId = ($ids | Select-Object -First 1).ToString().Trim()
            }
        } catch {
            $containerId = ''
        }
    }
    if (-not $containerId) {
        return ''
    }

    $safeId = $CaptchaId -replace "'", "''"
    $sql = "SELECT captcha_value FROM sys_captcha_code WHERE id = '" + $safeId + "' LIMIT 1;"
    try {
        $rows = & docker exec -e "MYSQL_PWD=$dbPassword" $containerId mysql -uroot -N -B cebrisk -e $sql 2>$null
        if ($LASTEXITCODE -eq 0 -and $rows) {
            foreach ($row in $rows) {
                $value = "$row".Trim()
                if ($value) {
                    return $value
                }
            }
        }
    } catch {
        return ''
    }
    return ''
}

# ------------------------------------------------------------------ 1. Frontend and backend health
$portal = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/'
$portalPassed = ($portal.StatusCode -eq 200) -and ($portal.Content -match '<html')
Add-Result -Name '前端入口 http://localhost:8080' -Passed $portalPassed -ElapsedMs $portal.ElapsedMs `
    -Detail ("HTTP {0}" -f $portal.StatusCode)

$health = Invoke-SmokeApi -BaseUrl $AppUrl -Method 'GET' -Path '/actuator/health'
$healthPassed = ($health.StatusCode -eq 200) -and ($health.Json -ne $null) -and ("$($health.Json.status)" -eq 'UP')
Add-Result -Name '后端健康检查 /actuator/health' -Passed $healthPassed -ElapsedMs $health.ElapsedMs `
    -Detail ("HTTP {0}, status={1}" -f $health.StatusCode, $(if ($health.Json) { $health.Json.status } else { 'unknown' }))

# ------------------------------------------------------------------ 2. Login flow
$captcha = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/auth/captcha'
$captchaId = ''
if ($captcha.Json -and $captcha.Json.data) {
    $captchaId = "$($captcha.Json.data.captchaId)"
}
$captchaPassed = ($captcha.StatusCode -eq 200) -and ($captchaId -ne '')
Add-Result -Name '登录-获取验证码' -Passed $captchaPassed -ElapsedMs $captcha.ElapsedMs `
    -Detail ("HTTP {0}" -f $captcha.StatusCode)

$token = ''
$login = $null
if ($captchaPassed) {
    $captchaCode = Get-DemoCaptchaCode -CaptchaId $captchaId
    $login = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/auth/login' `
        -Body @{
            username = $Username
            password = $Password
            captchaId = $captchaId
            captchaCode = $captchaCode
        }
    if ($login.Json -and $login.Json.data -and $login.Json.data.accessToken) {
        $token = "$($login.Json.data.accessToken)"
    }
    $loginPassed = ($login.StatusCode -eq 200) -and ($token -ne '')
    $loginDetail = "HTTP {0}" -f $login.StatusCode
    if (-not $loginPassed) {
        $loginDetail = $loginDetail + '; 请确认演示账号与 MySQL 容器可访问（验证码从 sys_captcha_code 读取）'
    }
    Add-Result -Name '登录-账号密码与验证码换取 JWT' -Passed $loginPassed -ElapsedMs $login.ElapsedMs -Detail $loginDetail
} else {
    Add-Result -Name '登录-账号密码与验证码换取 JWT' -Passed $false -ElapsedMs 0 -Detail '验证码获取失败'
}

$profile = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/platform/profile' -Token $token
$profilePassed = ($profile.StatusCode -eq 200) -and ($profile.Json -ne $null) -and ($profile.Json.data -ne $null) `
    -and ($profile.Json.data.user -ne $null) -and ($profile.Json.data.permissions.Count -gt 0)
Add-Result -Name '登录流-Profile 权限与菜单' -Passed $profilePassed -ElapsedMs $profile.ElapsedMs `
    -Detail ("HTTP {0}" -f $profile.StatusCode)

$capabilities = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/platform/capabilities' -Token $token
$moduleCount = 0
if ($capabilities.Json -and $capabilities.Json.data -and $capabilities.Json.data.modules) {
    $moduleCount = @($capabilities.Json.data.modules).Count
}
$capabilitiesPassed = ($capabilities.StatusCode -eq 200) -and ($moduleCount -gt 0)
Add-Result -Name '登录流-Capabilities 切片列表' -Passed $capabilitiesPassed -ElapsedMs $capabilities.ElapsedMs `
    -Detail ("HTTP {0}, modules={1}" -f $capabilities.StatusCode, $moduleCount)

# ------------------------------------------------------------------ 3. 15 core page list APIs
$pageProbes = @(
    @{ Name = '数据源'; Path = '/api/v1/admin/datasources' },
    @{ Name = '模型'; Path = '/api/v1/admin/models?page=1&pageSize=20' },
    @{ Name = '插件'; Path = '/api/v1/admin/plugins' },
    @{ Name = '任务'; Path = '/api/v1/admin/etl/logs?page=1&pageSize=20' },
    @{ Name = '缓存'; Path = '/api/v1/admin/cache/invalidation-logs?page=1&pageSize=20' },
    @{ Name = '组合'; Path = '/api/v1/md/portfolios?page=1&pageSize=20' },
    @{ Name = '标的'; Path = '/api/v1/md/assets?page=1&pageSize=20' },
    @{ Name = '分类树'; Path = '/api/v1/md/classes/tree' },
    @{ Name = '标签'; Path = '/api/v1/md/labels?page=1&pageSize=20' },
    @{ Name = '基准'; Path = '/api/v1/md/benchmarks/schemes' },
    @{ Name = '监控概览'; Path = '/api/v1/monitoring/runtime/overview/summary' },
    @{ Name = '监控指标'; Path = '/api/v1/monitoring/config/indicators?page=1&pageSize=20' },
    @{ Name = '整改'; Path = '/api/v1/monitoring/runtime/rectifications?page=1&pageSize=20' },
    @{ Name = '五级分类'; Path = '/api/v1/fivelevel/classifications?page=1&pageSize=20' },
    @{ Name = '三单'; Path = '/api/v1/threelist/summary?page=1&pageSize=20' }
)

$index = 0
foreach ($probe in $pageProbes) {
    $index++
    $resp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path $probe.Path -Token $token
    $apiCodeOk = (($resp.Json -ne $null) -and ("$($resp.Json.code)" -eq '0')) -or ($resp.Content -match '"code"\s*:\s*"0"')
    $passed = ($resp.StatusCode -eq 200) -and $apiCodeOk
    $detail = "HTTP {0}" -f $resp.StatusCode
    if (-not $passed) {
        $detail = $detail + ", code=" + $(if ($resp.Json) { $resp.Json.code } else { 'n/a' })
    }
    Add-Result -Name ("页面{0:D2}-{1}只读列表" -f $index, $probe.Name) -Passed $passed -ElapsedMs $resp.ElapsedMs -Detail $detail
}

# ------------------------------------------------------------------ 4. Read-only SQL unit model trial query
$modelResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path ("/api/v1/platform/models/{0}/query" -f $ModelCode) `
    -Token $token -Body @{ maxRows = 10 }
$modelRows = -1
if ($modelResp.Json -and $modelResp.Json.data -and $modelResp.Json.data.rows) {
    $modelRows = @($modelResp.Json.data.rows).Count
}
$modelPassed = ($modelResp.StatusCode -eq 200) -and ($modelResp.Json -ne $null) -and ("$($modelResp.Json.code)" -eq '0') `
    -and ($modelResp.Json.data -ne $null) -and ($modelResp.Json.data.columns -ne $null) -and ($modelRows -ge 0)
Add-Result -Name ("模型试跑-{0}" -f $ModelCode) -Passed $modelPassed -ElapsedMs $modelResp.ElapsedMs `
    -Detail ("HTTP {0}, rows={1}" -f $modelResp.StatusCode, $modelRows)

# ------------------------------------------------------------------ 5. Unauthenticated security check
$unauth = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/platform/profile'
$unauthPassed = ($unauth.StatusCode -eq 401)
Add-Result -Name '安全-未认证请求返回 401' -Passed $unauthPassed -ElapsedMs $unauth.ElapsedMs `
    -Detail ("HTTP {0}" -f $unauth.StatusCode)

# ------------------------------------------------------------------ Summary
$script:TotalWatch.Stop()
$failed = @($script:Results | Where-Object { -not $_.Passed })
$passedCount = $script:Results.Count - $failed.Count
Write-Host ''
Write-Host ("Summary: {0}/{1} passed, {2} failed, {3} ms" -f $passedCount, $script:Results.Count, $failed.Count, [math]::Round($script:TotalWatch.Elapsed.TotalMilliseconds, 1))
if ($failed.Count -gt 0) {
    Write-Host 'Failed checks:'
    foreach ($item in $failed) {
        Write-Host ("  - {0}: {1}" -f $item.Name, $item.Detail)
    }
    exit 1
}
exit 0
