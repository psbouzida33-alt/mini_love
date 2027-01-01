# Tests the Firebase security rules in the local emulator. No Firebase account is used.
# Example: .\firebase.ps1 test
$env:JAVA_HOME = 'E:\Android\jdk25'
$env:PATH = "E:\Android\node;E:\Android\jdk25\bin;$env:PATH"
$env:npm_config_cache = 'E:\Android\npm-cache'
$env:FIREBASE_EMULATORS_PATH = 'E:\Android\firebase-emulators'
$env:TEMP = 'E:\Android\tmp'
$env:TMP = 'E:\Android\tmp'
Push-Location "$PSScriptRoot\firebase"
try { & npm.cmd run @args } finally { Pop-Location }
exit $LASTEXITCODE
