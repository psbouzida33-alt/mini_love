# Runs Gradle with every large file kept on drive E, because drive C is nearly full.
# Example: .\dev.ps1 assembleDebug
$env:JAVA_HOME = 'C:\Android\jdk17'
$env:GRADLE_USER_HOME = 'E:\Android\gradle-home'
$env:TEMP = 'E:\Android\tmp'
$env:TMP = 'E:\Android\tmp'
& "$PSScriptRoot\gradlew.bat" -p $PSScriptRoot @args
exit $LASTEXITCODE
