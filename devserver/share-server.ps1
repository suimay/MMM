param(
    [int]$Port=18080,
    [int]$DatabasePort=54339,
    [string]$DataDirectory,
    [switch]$Headless
)
$ErrorActionPreference='Stop'
. (Join-Path $PSScriptRoot 'tunnel-common.ps1')
$repoRoot=Split-Path -Parent $PSScriptRoot
if (-not $DataDirectory) { $DataDirectory=Join-Path $env:USERPROFILE '.mmm\tunnel-server' }
$DataDirectory=[IO.Path]::GetFullPath($DataDirectory)
[IO.Directory]::CreateDirectory($DataDirectory) | Out-Null
$runtime=Join-Path $DataDirectory 'session'
[IO.Directory]::CreateDirectory($runtime) | Out-Null
$stateFile=Join-Path $runtime 'connection.json'
$stopFile=Join-Path $runtime 'stop.request'
$script:closing=$false
$server=$null;$tunnel=$null;$lock=$null;$form=$null;$publicUrl=$null
$script:lastStatus=''

function Update-ShareStatus([string]$Message) {
    if ($Headless) { if ($script:lastStatus -ne $Message) { Write-Output $Message;$script:lastStatus=$Message } }
    else { $status.Text=$Message;[Windows.Forms.Application]::DoEvents() }
    if ($script:closing) { throw [OperationCanceledException]::new() }
}
function Wait-Share([scriptblock]$Ready,[int]$Seconds,[string]$Message) {
    $until=[DateTime]::UtcNow.AddSeconds($Seconds)
    do {
        Update-ShareStatus $Message
        if (Test-Path -LiteralPath $stopFile) { $script:closing=$true;throw [OperationCanceledException]::new() }
        if ($server -and $server.Process.HasExited) { throw "서버가 종료됐습니다. 로그: $runtime" }
        if ($tunnel -and $tunnel.Process.HasExited) { throw "터널이 종료됐습니다. 로그: $runtime" }
        if (& $Ready) { return }
        Start-Sleep -Milliseconds 250
    } while ([DateTime]::UtcNow -lt $until)
    throw "$Message 작업의 대기 시간이 지났습니다. 인터넷 연결과 로그를 확인하세요: $runtime"
}
function Write-ShareState([bool]$Running) {
    $state=[ordered]@{ running=$Running; url=$publicUrl; hostPid=$PID; serverPid=if($server){$server.Process.Id}else{$null}; tunnelPid=if($tunnel){$tunnel.Process.Id}else{$null}; dataDirectory=$DataDirectory; logDirectory=$runtime; stopFile=$stopFile; updatedAt=[DateTime]::UtcNow.ToString('o') }
    [IO.File]::WriteAllText($stateFile,($state|ConvertTo-Json),[Text.UTF8Encoding]::new($false))
}

try {
    if ($Port -lt 1024 -or $Port -gt 65535 -or $DatabasePort -lt 1024 -or $DatabasePort -gt 65535 -or $Port -eq $DatabasePort) { throw '서버와 DB에 서로 다른 1024~65535 포트를 지정하세요.' }
    $lock=[IO.File]::Open((Join-Path $DataDirectory 'share.lock'),[IO.FileMode]::OpenOrCreate,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)
    if (Test-Path -LiteralPath $stopFile) { Remove-Item -LiteralPath $stopFile -Force }
    Test-MmmFreePort $Port
    Test-MmmFreePort $DatabasePort
    if (-not $Headless) {
        Add-Type -AssemblyName System.Windows.Forms
        Add-Type -AssemblyName System.Drawing
        [Windows.Forms.Application]::EnableVisualStyles()
        $form=New-Object Windows.Forms.Form
        $form.Text='MMM · 공동 서버';$form.Size=New-Object Drawing.Size(740,340)
        $form.StartPosition='CenterScreen';$form.Font=New-Object Drawing.Font('Malgun Gothic',10)
        $form.FormBorderStyle='FixedDialog';$form.MaximizeBox=$false
        $status=New-Object Windows.Forms.Label
        $status.SetBounds(24,20,680,40);$status.Text='공유 서버 준비 중';$form.Controls.Add($status)
        $caption=New-Object Windows.Forms.Label
        $caption.SetBounds(24,68,680,26);$caption.Text='초대받는 분에게 전달할 서버 주소';$form.Controls.Add($caption)
        $address=New-Object Windows.Forms.TextBox
        $address.SetBounds(24,98,680,30);$address.ReadOnly=$true;$form.Controls.Add($address)
        $note=New-Object Windows.Forms.Label
        $note.SetBounds(24,142,680,58);$note.Text="이 창을 열어두면 다른 컴퓨터에서 접속할 수 있어요.`r`n터널을 다시 시작하면 주소는 바뀌고, 저장한 계정과 곡은 유지됩니다.";$form.Controls.Add($note)
        $copy=New-Object Windows.Forms.Button
        $copy.SetBounds(24,218,150,38);$copy.Text='서버 주소 복사';$copy.Enabled=$false
        $copy.Add_Click({[Windows.Forms.Clipboard]::SetText($publicUrl)});$form.Controls.Add($copy)
        $open=New-Object Windows.Forms.Button
        $open.SetBounds(186,218,170,38);$open.Text='내 앱 원격으로 열기';$open.Enabled=$false
        $open.Add_Click({
            $launcher=Join-Path $repoRoot 'app\src\main\java\mmm\ClientLauncher.java'
            $launchArgs=if(Test-Path -LiteralPath $launcher) {
                @('--source','21',$launcher,$repoRoot,"--server=$publicUrl")
            } else { @('-jar',(Get-MmmClientJar $repoRoot),"--server=$publicUrl") }
            $arguments=$launchArgs|ForEach-Object {ConvertTo-MmmArgument $_}
            Start-Process -FilePath $java -ArgumentList ($arguments -join ' ') -WindowStyle Hidden | Out-Null
        });$form.Controls.Add($open)
        $close=New-Object Windows.Forms.Button
        $close.SetBounds(550,218,154,38);$close.Text='공유 종료';$close.Add_Click({$form.Close()});$form.Controls.Add($close)
        $form.Add_FormClosing({$script:closing=$true})
        # A hidden PowerShell console can pass SW_HIDE to the first window's Show.
        # Show again after consuming that startup flag so the control window is visible.
        $form.Show();$form.Hide();$form.Show();[Windows.Forms.Application]::DoEvents()
    }
    Update-ShareStatus 'Cloudflare 연결 도구를 확인하고 있어요…'
    $cloudflared=Get-MmmCloudflared $PSScriptRoot
    $java=Get-MmmJava $repoRoot
    $jar=Join-Path $repoRoot 'devserver\target\MMM-dev-server.jar'
    if (-not (Test-Path -LiteralPath $jar)) { $jar=Join-Path $repoRoot 'server\MMM-dev-server.jar' }
    if (-not (Test-Path -LiteralPath $jar)) { throw '서버 실행 파일이 없습니다. build-m2.ps1로 빌드하거나 실행 묶음을 다시 받아주세요.' }
    # Run an isolated copy so rebuilding the source cannot replace a running Spring Boot archive.
    $runningJar=Join-Path $runtime 'MMM-dev-server.jar'
    Copy-Item -LiteralPath $jar -Destination $runningJar -Force
    $jar=$runningJar
    $server=Start-MmmChild $java @('-jar',$jar,"--port=$Port","--db-port=$DatabasePort","--data=$DataDirectory",'--stdin-control') (Join-Path $runtime 'server') -StdinControl
    $local="http://127.0.0.1:$Port"
    Wait-Share {Test-MmmHealth $local} 60 'Spring Boot 서버와 저장소를 준비하고 있어요…'
    $config=Join-Path $runtime 'quick-tunnel.yml'
    [IO.File]::WriteAllText($config,"{}",[Text.UTF8Encoding]::new($false))
    $tunnelPrefix=Join-Path $runtime 'cloudflare'
    $tunnel=Start-MmmChild $cloudflared @('tunnel','--config',$config,'--no-autoupdate','--protocol','http2','--metrics','127.0.0.1:0','--url',$local) $tunnelPrefix
    Wait-Share { $script:publicUrl=Get-MmmTunnelUrl $tunnelPrefix; [bool]$script:publicUrl } 60 '다른 컴퓨터에서 사용할 주소를 만들고 있어요…'
    Wait-Share {Test-MmmHealth $publicUrl} 180 '외부 HTTPS 연결을 확인하고 있어요…'
    Write-ShareState $true
    Update-ShareStatus '공유 준비 완료 · 서버 주소와 초대 코드를 함께 전달하세요.'
    if ($Headless) {
        Write-Output "MMM_SHARED_URL=$publicUrl"
        Write-Output "MMM_SHARE_STATE=$stateFile"
        while (-not (Test-Path -LiteralPath $stopFile)) {
            if ($server.Process.HasExited -or $tunnel.Process.HasExited) { throw "서버 또는 터널이 종료됐습니다. 로그: $runtime" }
            Start-Sleep -Milliseconds 500
        }
    } else {
        $address.Text=$publicUrl;$copy.Enabled=$true;$open.Enabled=$true
        $watch=New-Object Windows.Forms.Timer;$watch.Interval=1000
        $watch.Add_Tick({
            if (Test-Path -LiteralPath $stopFile) {$form.Close();return}
            if($server.Process.HasExited -or $tunnel.Process.HasExited){$status.Text='연결이 종료됐습니다. 공유 종료 후 다시 실행하세요.';$copy.Enabled=$false;$open.Enabled=$false}
        })
        $watch.Start();[Windows.Forms.Application]::Run($form);$watch.Stop();$watch.Dispose()
    }
} catch {
    if (-not $script:closing) {
        if ($Headless) { Write-Error $_ }
        else { Add-Type -AssemblyName System.Windows.Forms;[Windows.Forms.MessageBox]::Show($_.Exception.Message,'MMM · 공유 서버')|Out-Null }
    }
} finally {
    if ($lock) {
        Write-ShareState $false
        try {Stop-MmmChild $tunnel} finally {Stop-MmmChild $server;$lock.Dispose()}
    }
    if ($form) {$form.Dispose()}
}
