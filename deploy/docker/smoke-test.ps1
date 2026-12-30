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
    @{ Name = '三单'; Path = '/api/v1/threelist/summary?page=1&pageSize=20' },
    @{ Name = '绩效规模分档'; Path = '/api/v1/performance/scale-configs' },
    @{ Name = '绩效同业组'; Path = '/api/v1/performance/competition-groups?page=1&pageSize=10' },
    @{ Name = '绩效胜率时序'; Path = '/api/v1/performance/winrate/timeseries?portId=DEMO_PTL_001&startDate=2026-12-03&endDate=2026-12-30' },
    @{ Name = '绩效收益分解'; Path = '/api/v1/performance/attribution/contributions?portId=DEMO_PTL_001&bizDate=2026-12-30' },
    @{ Name = '绩效报告列表'; Path = '/api/v1/performance/reports/panels' }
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

# ------------------------------------------------------------------ 6. Phase 3D stress-test probes
$scenarioResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/stresstest/config/scenarios' -Token $token
$scenarioList = @()
if ($scenarioResp.Json -and $scenarioResp.Json.data) {
    $scenarioList = @($scenarioResp.Json.data)
}
$scenarioId = $null
foreach ($item in $scenarioList) {
    if ("$($item.scenarioCode)" -eq 'ST_SCENE_RATE_50BP') { $scenarioId = $item.id }
}
$scenarioPassed = ($scenarioResp.StatusCode -eq 200) -and ($scenarioList.Count -gt 0) -and ($null -ne $scenarioId)
Add-Result -Name '压测-情景列表' -Passed $scenarioPassed -ElapsedMs $scenarioResp.ElapsedMs `
    -Detail ("HTTP {0}, scenarios={1}" -f $scenarioResp.StatusCode, $scenarioList.Count)

$templateResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/stresstest/config/templates' -Token $token
$templateList = @()
if ($templateResp.Json -and $templateResp.Json.data) {
    $templateList = @($templateResp.Json.data)
}
$templateId = $null
foreach ($item in $templateList) {
    if ("$($item.templateCode)" -eq 'ST_TPL_RATE') { $templateId = $item.id }
}
$templatePassed = ($templateResp.StatusCode -eq 200) -and ($templateList.Count -gt 0) -and ($null -ne $templateId)
Add-Result -Name '压测-模板列表' -Passed $templatePassed -ElapsedMs $templateResp.ElapsedMs `
    -Detail ("HTTP {0}, templates={1}" -f $templateResp.StatusCode, $templateList.Count)

$stressTaskId = ''
$stressSubmitPassed = $false
$stressSubmitMs = 0
$stressSubmitDetail = '前置情景/模板未就绪'
if ($scenarioPassed -and $templatePassed) {
    $stressBody = @{
        templateId = $templateId
        scenarioId = $scenarioId
        portIds = @('DEMO_PTL_001')
        bizDate = '2026-12-30'
        engineType = 'local-deterministic'
    }
    $stressSubmit = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/stresstest/tasks' `
        -Token $token -Body $stressBody
    $stressSubmitMs = $stressSubmit.ElapsedMs
    if ($stressSubmit.Json -and $stressSubmit.Json.data -and $stressSubmit.Json.data.taskId) {
        $stressTaskId = "$($stressSubmit.Json.data.taskId)"
    }
    $stressSubmitPassed = ($stressSubmit.StatusCode -eq 200) -and ("$($stressSubmit.Json.code)" -eq '0') `
        -and ($stressTaskId -ne '')
    $stressSubmitDetail = ("HTTP {0}, taskId={1}" -f $stressSubmit.StatusCode, $stressTaskId)
} else {
    $stressSubmitMs = 0
}
Add-Result -Name '压测-提交 local-deterministic 任务' -Passed $stressSubmitPassed -ElapsedMs $stressSubmitMs `
    -Detail $stressSubmitDetail

$stressTaskStatus = ''
$stressTaskProgress = 0
$stressPollWatch = [System.Diagnostics.Stopwatch]::StartNew()
if ($stressTaskId) {
    $stressPollDeadline = (Get-Date).AddSeconds([Math]::Max($TimeoutSec, 30))
    while ((Get-Date) -lt $stressPollDeadline) {
        $stressTaskResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
            -Path ("/api/v1/stresstest/tasks/{0}" -f $stressTaskId) -Token $token
        if ($stressTaskResp.StatusCode -eq 200 -and $stressTaskResp.Json -and $stressTaskResp.Json.data) {
            $stressTaskStatus = "$($stressTaskResp.Json.data.status)"
            try { $stressTaskProgress = [int]$stressTaskResp.Json.data.progress } catch { $stressTaskProgress = 0 }
            if ($stressTaskStatus -eq 'SUCCEEDED' -or $stressTaskStatus -eq 'FAILED' `
                    -or $stressTaskStatus -eq 'CANCELLED' -or $stressTaskStatus -eq 'TIMEOUT') {
                break
            }
        }
        Start-Sleep -Milliseconds 500
    }
}
$stressPollWatch.Stop()
$stressPollPassed = ($stressTaskStatus -eq 'SUCCEEDED') -and ($stressTaskProgress -eq 100)
Add-Result -Name '压测-轮询任务至 SUCCEEDED' -Passed $stressPollPassed `
    -ElapsedMs ([math]::Round($stressPollWatch.Elapsed.TotalMilliseconds, 1)) `
    -Detail ("status={0}, progress={1}" -f $stressTaskStatus, $stressTaskProgress)

$stressResultPassed = $false
$stressResultMs = 0
$stressResultDetail = '任务未成功，跳过结果校验'
if ($stressPollPassed) {
    $portfolioResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
        -Path ("/api/v1/stresstest/results/{0}/portfolios" -f $stressTaskId) -Token $token
    $assetResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
        -Path ("/api/v1/stresstest/results/{0}/assets?page=1&pageSize=10" -f $stressTaskId) -Token $token
    $explainResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
        -Path ("/api/v1/stresstest/results/{0}/explain?portId=DEMO_PTL_001&indId=NET_VALUE_FALL_AMT" -f $stressTaskId) `
        -Token $token
    $portfolioCount = 0
    if ($portfolioResp.Json -and $portfolioResp.Json.data -and $portfolioResp.Json.data.items) {
        $portfolioCount = @($portfolioResp.Json.data.items).Count
    }
    $assetCount = 0
    if ($assetResp.Json -and $assetResp.Json.data -and $assetResp.Json.data.items) {
        $assetCount = @($assetResp.Json.data.items).Count
    }
    $calcProc = ''
    if ($explainResp.Json -and $explainResp.Json.data -and $null -ne $explainResp.Json.data.calcProc) {
        $calcProc = "$($explainResp.Json.data.calcProc)"
    }
    $stressResultMs = $portfolioResp.ElapsedMs + $assetResp.ElapsedMs + $explainResp.ElapsedMs
    $stressResultPassed = ($portfolioResp.StatusCode -eq 200) -and ("$($portfolioResp.Json.code)" -eq '0') `
        -and ($portfolioCount -gt 0) -and ($assetResp.StatusCode -eq 200) -and ("$($assetResp.Json.code)" -eq '0') `
        -and ($assetCount -gt 0) -and ($explainResp.StatusCode -eq 200) -and ("$($explainResp.Json.code)" -eq '0') `
        -and ($calcProc -ne '')
    $stressResultDetail = ("portfolios={0}, assets={1}, calcProcLen={2}" -f `
            $portfolioCount, $assetCount, $calcProc.Length)
}
Add-Result -Name '压测-结果与 CALC_PROC 校验' -Passed $stressResultPassed -ElapsedMs $stressResultMs -Detail $stressResultDetail

$factorBody = @{
    portId = 'DEMO_PTL_001'
    bizDate = '2026-12-30'
    factorType = 'RATE'
    baseNav = 1000000
    modifiedDuration = 4
    shockBp = 50
}
$factorResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/stresstest/factor-calc/simulate' `
    -Token $token -Body $factorBody
$factorPnl = $null
$factorCalcProc = ''
if ($factorResp.Json -and $factorResp.Json.data) {
    if ($null -ne $factorResp.Json.data.pnl) { $factorPnl = $factorResp.Json.data.pnl }
    if ($null -ne $factorResp.Json.data.calcProc) { $factorCalcProc = "$($factorResp.Json.data.calcProc)" }
}
$factorPnlOk = $false
if ($null -ne $factorPnl) {
    try { $factorPnlOk = ([math]::Abs([decimal]$factorPnl - [decimal]'-20000.000000') -le 0.000001) } catch { $factorPnlOk = $false }
}
$factorPassed = ($factorResp.StatusCode -eq 200) -and ("$($factorResp.Json.code)" -eq '0') `
    -and $factorPnlOk -and ($factorCalcProc -ne '')
Add-Result -Name '压测-factor-calc/simulate 试算' -Passed $factorPassed -ElapsedMs $factorResp.ElapsedMs `
    -Detail ("HTTP {0}, pnl={1}, calcProcLen={2}" -f $factorResp.StatusCode, $factorPnl, $factorCalcProc.Length)

# ------------------------------------------------------------------ 7. Phase 4A probes
$semanticResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' `
    -Path '/api/v1/datamid/semantic/views/v_portfolio_kpi_overview/query' -Token $token `
    -Body @{ pageNo = 1; pageSize = 5 }
$semanticData = $null
if ($semanticResp.Json -and $semanticResp.Json.data) { $semanticData = $semanticResp.Json.data }
$semanticPassed = ($semanticResp.StatusCode -eq 200) -and ("$($semanticResp.Json.code)" -eq '0') `
    -and ($null -ne $semanticData) -and ($null -ne $semanticData.columns) `
    -and ($null -ne $semanticData.total) -and ($null -ne $semanticData.items)
$semanticDetail = "HTTP {0}" -f $semanticResp.StatusCode
if ($semanticPassed) {
    $semanticDetail = $semanticDetail + (", total={0}, columns={1}" -f $semanticData.total, @($semanticData.columns).Count)
}
Add-Result -Name 'Phase4A-语义视图查询' -Passed $semanticPassed -ElapsedMs $semanticResp.ElapsedMs -Detail $semanticDetail

$dqRulesResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/platform/dq/rules' -Token $token
$dqRuleCount = 0
if ($dqRulesResp.Json -and $dqRulesResp.Json.data) { $dqRuleCount = @($dqRulesResp.Json.data).Count }
$dqRulesPassed = ($dqRulesResp.StatusCode -eq 200) -and ("$($dqRulesResp.Json.code)" -eq '0') -and ($dqRuleCount -ge 4)
Add-Result -Name 'Phase4A-数据质量探针规则' -Passed $dqRulesPassed -ElapsedMs $dqRulesResp.ElapsedMs `
    -Detail ("HTTP {0}, rules={1}" -f $dqRulesResp.StatusCode, $dqRuleCount)

$dqRunResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/platform/dq/run' -Token $token -Body @{}
$dqRunId = ''
$dqRunRuleCount = 0
if ($dqRunResp.Json -and $dqRunResp.Json.data) {
    if ($null -ne $dqRunResp.Json.data.runId) { $dqRunId = "$($dqRunResp.Json.data.runId)" }
    if ($dqRunResp.Json.data.rules) { $dqRunRuleCount = @($dqRunResp.Json.data.rules).Count }
}
$dqLatestResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' -Path '/api/v1/platform/dq/runs/latest' -Token $token
$dqLatestId = ''
if ($dqLatestResp.Json -and $dqLatestResp.Json.data -and $null -ne $dqLatestResp.Json.data.runId) {
    $dqLatestId = "$($dqLatestResp.Json.data.runId)"
}
$dqRunPassed = ($dqRunResp.StatusCode -eq 200) -and ("$($dqRunResp.Json.code)" -eq '0') `
    -and ($dqRunId -ne '') -and ($dqRunRuleCount -ge 4) `
    -and ($dqLatestResp.StatusCode -eq 200) -and ("$($dqLatestResp.Json.code)" -eq '0') `
    -and ($dqLatestId -eq $dqRunId)
Add-Result -Name 'Phase4A-数据质量探针巡检与最新结果' -Passed $dqRunPassed `
    -ElapsedMs ($dqRunResp.ElapsedMs + $dqLatestResp.ElapsedMs) `
    -Detail ("runId={0}, rules={1}, latestRunId={2}" -f $dqRunId, $dqRunRuleCount, $dqLatestId)

$packExportResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/platform/config-packs/export' `
    -Token $token -Body @{ packName = 'smoke-pack' }
$packData = $null
if ($packExportResp.Json -and $packExportResp.Json.data) { $packData = $packExportResp.Json.data }
$packChecksum = ''
if ($null -ne $packData -and $null -ne $packData.checksum) { $packChecksum = "$($packData.checksum)" }
$packExportPassed = ($packExportResp.StatusCode -eq 200) -and ("$($packExportResp.Json.code)" -eq '0') `
    -and ($packChecksum.Length -eq 64) -and ($null -ne $packData.payload)
Add-Result -Name 'Phase4A-标品配置包导出' -Passed $packExportPassed -ElapsedMs $packExportResp.ElapsedMs `
    -Detail ("HTTP {0}, checksumLen={1}" -f $packExportResp.StatusCode, $packChecksum.Length)

$packDryPassed = $false
$packDryMs = 0
$packDryDetail = '配置包导出失败，跳过 Dry-Run'
if ($packExportPassed) {
    $packDryResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'POST' -Path '/api/v1/platform/config-packs/import/dry-run' `
        -Token $token -Body $packData
    $packDryMs = $packDryResp.ElapsedMs
    $drySummary = $null
    if ($packDryResp.Json -and $packDryResp.Json.data) { $drySummary = $packDryResp.Json.data.summary }
    $packDryPassed = ($packDryResp.StatusCode -eq 200) -and ("$($packDryResp.Json.code)" -eq '0') `
        -and ($null -ne $drySummary) -and ([int]$drySummary.added -eq 0) -and ([int]$drySummary.modified -eq 0)
    $packDryDetail = ("HTTP {0}, added={1}, modified={2}, unchanged={3}" -f $packDryResp.StatusCode, `
            $(if ($drySummary) { $drySummary.added } else { 'n/a' }), `
            $(if ($drySummary) { $drySummary.modified } else { 'n/a' }), `
            $(if ($drySummary) { $drySummary.unchanged } else { 'n/a' }))
}
Add-Result -Name 'Phase4A-标品配置包 Dry-Run 差分' -Passed $packDryPassed -ElapsedMs $packDryMs -Detail $packDryDetail

$narrowOverviewResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
    -Path '/api/v1/monitoring/runtime/overview/summary?bizDate=2026-12-30' -Token $token
$narrowOverviewCodeOk = ($narrowOverviewResp.Content -match '"code"\s*:\s*"0"')
$narrowOverviewPassed = ($narrowOverviewResp.StatusCode -eq 200) -and $narrowOverviewCodeOk `
    -and ($narrowOverviewResp.Json -ne $null) -and ($narrowOverviewResp.Json.data -ne $null)
Add-Result -Name 'Phase4A-窄表看板-监控概览' -Passed $narrowOverviewPassed -ElapsedMs $narrowOverviewResp.ElapsedMs `
    -Detail ("HTTP {0}" -f $narrowOverviewResp.StatusCode)

$narrowRankResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
    -Path '/api/v1/performance/winrate/summary?portId=DEMO_PTL_001&bizDate=2026-12-30' -Token $token
$narrowRankCodeOk = ($narrowRankResp.Content -match '"code"\s*:\s*"0"')
$narrowRankPassed = ($narrowRankResp.StatusCode -eq 200) -and $narrowRankCodeOk
Add-Result -Name 'Phase4A-窄表看板-绩效排名' -Passed $narrowRankPassed -ElapsedMs $narrowRankResp.ElapsedMs `
    -Detail ("HTTP {0}, codeOk={1}" -f $narrowRankResp.StatusCode, $narrowRankCodeOk)

$narrowStressPassed = $false
$narrowStressMs = 0
$narrowStressDetail = '压测任务未成功，跳过窄表压测摘要校验'
if ($stressTaskId) {
    $narrowStressResp = Invoke-SmokeApi -BaseUrl $PortalUrl -Method 'GET' `
        -Path ("/api/v1/stresstest/results/{0}/portfolios" -f $stressTaskId) -Token $token
    $narrowStressMs = $narrowStressResp.ElapsedMs
    $narrowStressPassed = ($narrowStressResp.StatusCode -eq 200) -and ("$($narrowStressResp.Json.code)" -eq '0') `
        -and ($narrowStressResp.Json.data -ne $null)
    $narrowStressDetail = ("HTTP {0}" -f $narrowStressResp.StatusCode)
}
Add-Result -Name 'Phase4A-窄表看板-压测摘要' -Passed $narrowStressPassed -ElapsedMs $narrowStressMs -Detail $narrowStressDetail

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
