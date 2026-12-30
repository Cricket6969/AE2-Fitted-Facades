$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
$jdk = Get-ChildItem "$HOME\.gradle\jdks" -Directory -Filter 'eclipse*21-*' -ErrorAction SilentlyContinue |
    Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'bin\javac.exe') } | Select-Object -First 1
if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
if (!$args.Count) { $args = @('build') }
$client = $args -contains 'smokeClient' -or $args -contains 'runClient'
if ($client -and (Test-Path -LiteralPath '..\Toolkit\Checks\Test-ClientAvailable.ps1') -and
        !(& ..\Toolkit\Checks\Test-ClientAvailable.ps1 -Isolated:($args -contains 'smokeClient'))) {
    throw 'Client unavailable. Wait for the current test or interactive session to finish.'
}
$ae2 = '../Original_Mods/appliedenergistics2-19.2.20.jar'
if (!(Test-Path -LiteralPath $ae2)) {
    $ae2 = 'libs/appliedenergistics2-19.2.20.jar'
    if (!(Test-Path -LiteralPath $ae2)) {
        New-Item -ItemType Directory -Force libs | Out-Null
        Invoke-WebRequest -UseBasicParsing 'https://cdn.modrinth.com/data/XxWD5pD3/versions/7Ac6mXbf/appliedenergistics2-19.2.20.jar' -OutFile $ae2
    }
}
if ((Get-FileHash $ae2).Hash -ne '219CBF2B3E677567D843DDEEA568EDA75DB35DEA545B04B7B904C8587C264077') {
    throw 'AE2 checksum mismatch'
}
$guide = 'libs/guideme.jar'
if (!(Test-Path $guide)) {
    New-Item -ItemType Directory -Force libs | Out-Null
    if (Test-Path '../AE2MachineCompression/libs/guideme.jar') {
        Copy-Item -LiteralPath '../AE2MachineCompression/libs/guideme.jar' -Destination $guide
    } else {
        Invoke-WebRequest -UseBasicParsing 'https://cdn.modrinth.com/data/Ck4E7v7R/versions/QeYKsstN/guideme-21.1.22.jar' -OutFile $guide
    }
}
if ((Get-FileHash $guide).Hash -ne '108337FF98C706B18ED2FBEC077B3337BA72C08F8B46A273534886280E89EF0D') {
    throw 'GuideME checksum mismatch'
}
$testing = $args -contains 'runGameTestServer'
if ($testing -and ($args -contains 'build' -or $args -contains 'runClient' -or $args -contains 'jar')) {
    throw 'Run the server tests separately from building or playing.'
}
$start = [DateTime]::UtcNow
# Each source set keeps its own incremental compilation and resource history.
$profile = if ($testing) { 'server-tests' }
           elseif ($args -contains 'smokeClient' -or $args -contains 'checkSmoke') { 'client-tests' }
           else { 'production' }
& .\gradlew.bat --project-cache-dir ".gradle/$profile" @args
if ($LASTEXITCODE) { exit $LASTEXITCODE }
if ($args -contains 'smokeClient') {
    $log = Get-Item -LiteralPath 'build\smokeRun\logs\latest.log'
    if ($log.LastWriteTimeUtc -lt $start -or !(Select-String -LiteralPath $log.FullName -SimpleMatch 'Fitted facade client checks passed' -Quiet)) {
        throw 'Minecraft did not report completed facade screenshots.'
    }
}
if ($testing) {
    $log = Get-Item -LiteralPath 'build\gameTestRun\logs\latest.log'
    $count = @(Get-ChildItem src\gametest\java -Filter '*.java' -Recurse | Select-String -Pattern '^\s*@GameTest\s*\(').Count
    if (!$count -or $log.LastWriteTimeUtc -lt $start -or !(Select-String -LiteralPath $log.FullName -SimpleMatch "All $count required tests passed" -Quiet)) {
        throw "Minecraft did not report all $count required tests passing."
    }
}
exit 0
