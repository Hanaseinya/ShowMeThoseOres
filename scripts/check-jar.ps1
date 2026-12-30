param([Parameter(Mandatory)][string]$Jar)
$ErrorActionPreference = 'Stop'
$version = & "$PSScriptRoot/get-version.ps1" -Text (Get-Content -Raw gradle.properties)
$en = Get-Content -Raw src/client/resources/assets/showmethoseores/lang/en_us.json | ConvertFrom-Json -AsHashtable
$zh = Get-Content -Raw src/client/resources/assets/showmethoseores/lang/zh_cn.json | ConvertFrom-Json -AsHashtable
$missing = Compare-Object -CaseSensitive ($en.Keys | Sort-Object) ($zh.Keys | Sort-Object)
if ($missing) { throw "Language keys differ: $($missing | Out-String)" }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::OpenRead((Resolve-Path $Jar))
try {
    $entry = $archive.GetEntry('fabric.mod.json')
    if (-not $entry) { throw 'JAR has no fabric.mod.json' }
    $reader = [IO.StreamReader]::new($entry.Open())
    try { $metadata = $reader.ReadToEnd() | ConvertFrom-Json -AsHashtable } finally { $reader.Dispose() }
    if ($metadata.id -cne 'showmethoseores' -or $metadata.version -cne $version -or $metadata.environment -cne 'client') { throw 'Incorrect JAR metadata' }
    if (-not $metadata.entrypoints.client -or -not $metadata.entrypoints.'sodium:config_api_user') { throw 'Missing client or Sodium entrypoint' }
    if ($metadata.entrypoints.Keys | Where-Object { $_ -match '(?i)test' }) { throw 'JAR metadata contains a test entrypoint' }
    if ($archive.Entries.FullName | Where-Object { $_ -match '(?i)(^|/)(gametest|test)(/|\$)|(?:GameTest|Test)\.class$' }) { throw 'JAR contains test classes or resources' }
} finally { $archive.Dispose() }
Write-Host 'Language keys and JAR metadata verified.'
