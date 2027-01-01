# Builds the APK and the update.json that installed apps read. Publishes nothing.
# Raise versionCode and versionName in app/build.gradle.kts first.
# Example: .\release.ps1 -Notes "Pairing and messages"
param([string]$Notes = '')
$ErrorActionPreference = 'Stop'
$repo = 'https://github.com/psbouzida33-alt/mini_love'
& "$PSScriptRoot\dev.ps1" :app:assembleDebug --console=plain
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$built = Get-Content "$PSScriptRoot\app\build\outputs\apk\debug\output-metadata.json" -Raw | ConvertFrom-Json
$version = $built.elements[0].versionName
$name = "MiniLove-$version.apk"
$out = "$PSScriptRoot\release\v$version"
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item "$PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk" "$out\$name" -Force

$json = [ordered]@{
    versionCode = $built.elements[0].versionCode
    versionName = $version
    url         = "$repo/releases/download/v$version/$name"
    sha256      = (Get-FileHash "$out\$name" -Algorithm SHA256).Hash.ToLower()
    sizeBytes   = (Get-Item "$out\$name").Length
    notes       = $Notes
} | ConvertTo-Json
[IO.File]::WriteAllText("$out\update.json", $json)
"Ready in $out. Attach both files to a GitHub release tagged v$version."
