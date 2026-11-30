Set-StrictMode -Version 2
$ErrorActionPreference = 'Stop'

function Get-MmmJava([string]$RepoRoot) {
    $portable = Join-Path $RepoRoot 'app\tools\jdk21\bin\java.exe'
    if (Test-Path -LiteralPath $portable) { return $portable }
    if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        return (Join-Path $env:JAVA_HOME 'bin\java.exe')
    }
    return (Get-Command java.exe -ErrorAction Stop).Source
}

function Get-MmmClientJar([string]$RepoRoot) {
    $candidates = @('app\target\MMM-client.jar','app\build\client-latest.jar','app\build\MMM.jar','build\MMM.jar') | ForEach-Object {
        $candidate = Join-Path $RepoRoot $_
        if (Test-Path -LiteralPath $candidate) { Get-Item -LiteralPath $candidate }
    }
    if ($candidates) { return ($candidates | Sort-Object LastWriteTimeUtc -Descending | Select-Object -First 1).FullName }
    throw '앱 실행 파일이 없습니다. app/build.ps1로 앱을 빌드하거나 실행 묶음을 다시 받아주세요.'
}

function Get-MmmSha256([string]$Path) {
    $hash=[Security.Cryptography.SHA256]::Create()
    $stream=[IO.File]::OpenRead($Path)
    try { return [BitConverter]::ToString($hash.ComputeHash($stream)).Replace('-','').ToLowerInvariant() }
    finally { $stream.Dispose();$hash.Dispose() }
}

function Get-MmmCloudflared([string]$ScriptRoot) {
    $release = Get-Content -LiteralPath (Join-Path $ScriptRoot 'cloudflared-release.json') -Raw | ConvertFrom-Json
    $url = [uri]$release.url
    if ($url.Scheme -ne 'https' -or $url.Host -ne 'github.com' -or -not $url.AbsolutePath.StartsWith('/cloudflare/cloudflared/releases/download/')) {
        throw 'Cloudflare 공식 다운로드 주소를 확인하세요.'
    }
    $folder = Join-Path $ScriptRoot 'tools\cloudflared'
    [IO.Directory]::CreateDirectory($folder) | Out-Null
    $binary = Join-Path $folder 'cloudflared.exe'
    if (-not (Test-Path -LiteralPath $binary)) {
        $download = Join-Path $folder 'cloudflared.download'
        Invoke-WebRequest -UseBasicParsing -Uri $url.AbsoluteUri -OutFile $download -TimeoutSec 120
        if ((Get-MmmSha256 $download) -ne $release.sha256) {
            Remove-Item -LiteralPath $download -Force
            throw 'Cloudflare 다운로드 검증에 실패했습니다. 다시 실행하세요.'
        }
        Move-Item -LiteralPath $download -Destination $binary -Force
    }
    if ((Get-MmmSha256 $binary) -ne $release.sha256) {
        throw "Cloudflare 실행 파일이 검증된 버전과 다릅니다. $binary 파일을 확인하세요."
    }
    return $binary
}

function ConvertTo-MmmArgument([string]$Value) {
    # Windows CRT argument quoting, including spaces, embedded quotes and trailing backslashes.
    return '"' + [regex]::Replace($Value, '(\x5c*)("|$)', {
        param($match)
        $slashes = '\' * ($match.Groups[1].Length * 2)
        if ($match.Groups[2].Value -eq '"') { return $slashes + '\"' }
        return $slashes
    }) + '"'
}

function Start-MmmChild([string]$Executable,[string[]]$ChildArguments,[string]$LogPrefix,[switch]$StdinControl) {
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $Executable
    $info.Arguments = (($ChildArguments | ForEach-Object { ConvertTo-MmmArgument $_ }) -join ' ')
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.WindowStyle = [Diagnostics.ProcessWindowStyle]::Hidden
    $info.RedirectStandardInput = [bool]$StdinControl
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $process = New-Object Diagnostics.Process
    $process.StartInfo = $info
    $out = [IO.FileStream]::new($LogPrefix+'.out.log',[IO.FileMode]::Create,[IO.FileAccess]::Write,[IO.FileShare]::ReadWrite,1,$true)
    $err = [IO.FileStream]::new($LogPrefix+'.err.log',[IO.FileMode]::Create,[IO.FileAccess]::Write,[IO.FileShare]::ReadWrite,1,$true)
    try {
        if (-not $process.Start()) { throw '프로세스를 시작하지 못했습니다.' }
        # .NET copies streams asynchronously; PowerShell callbacks cannot run safely on these threads.
        $outTask = $process.StandardOutput.BaseStream.CopyToAsync($out)
        $errTask = $process.StandardError.BaseStream.CopyToAsync($err)
        return [pscustomobject]@{ Process=$process; Out=$out; Err=$err; OutTask=$outTask; ErrTask=$errTask; Stdin=[bool]$StdinControl }
    } catch { $out.Dispose();$err.Dispose();$process.Dispose();throw }
}

function Stop-MmmChild($Child) {
    if ($null -eq $Child) { return }
    try {
        if (-not $Child.Process.HasExited) {
            if ($Child.Stdin) {
                $Child.Process.StandardInput.WriteLine('stop')
                $Child.Process.StandardInput.Flush()
                if (-not $Child.Process.WaitForExit(15000)) { throw '서버 종료가 지연됩니다. 서버 로그를 확인하세요.' }
            } else { $Child.Process.Kill();$null=$Child.Process.WaitForExit(5000) }
        }
        $null=$Child.OutTask.Wait(3000);$null=$Child.ErrTask.Wait(3000)
    } finally { $Child.Out.Dispose();$Child.Err.Dispose();$Child.Process.Dispose() }
}

function Test-MmmFreePort([int]$Port) {
    $listener = New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback,$Port)
    try { $listener.Start() } catch { throw "포트 $Port 가 이미 사용 중입니다. 기존 서버를 종료하거나 다른 포트를 지정하세요." }
    finally { $listener.Stop() }
}

function Test-MmmHealth([string]$Address) {
    try {
        $reply = Invoke-RestMethod -UseBasicParsing -Uri ($Address.TrimEnd('/')+'/api/health') -TimeoutSec 3 -MaximumRedirection 0
        return $reply.status -eq 'ok'
    } catch { return $false }
}

function Get-MmmTunnelUrl([string]$LogPrefix) {
    foreach ($suffix in @('.err.log','.out.log')) {
        $path=$LogPrefix+$suffix
        if (Test-Path -LiteralPath $path) {
            $stream=[IO.File]::Open($path,[IO.FileMode]::Open,[IO.FileAccess]::Read,[IO.FileShare]::ReadWrite)
            $reader=[IO.StreamReader]::new($stream)
            try { $contents=$reader.ReadToEnd() } finally { $reader.Dispose() }
            $matches=[regex]::Matches($contents,'https://[a-z0-9-]+\.trycloudflare\.com')
            if ($matches.Count -gt 0) { return $matches[0].Value }
        }
    }
    return $null
}
