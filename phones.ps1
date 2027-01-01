# Runs TwoPhonesTest. Started by ".\firebase.ps1 phones", which provides the emulator.
$env:MINILOVE_EMULATOR = '1'
& "$PSScriptRoot\dev.ps1" :app:testDebugUnitTest --tests '*TwoPhonesTest' --rerun --no-configuration-cache --console=plain --max-workers=2
exit $LASTEXITCODE
