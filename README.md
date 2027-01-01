# Mini Love

A private messaging app for one couple. Specs: `DESIGN.md`, `ARCHITECTURE.md` and `BUILD_PLAN.md` in the `mini love` folder on the desktop.

## Commands

Run these in PowerShell from this folder. `dev.ps1` keeps Gradle's large files on drive E.

| Command | Result |
|---|---|
| `.\dev.ps1 assembleDebug` | Debug APK in `app/build/outputs/apk/debug` |
| `.\dev.ps1 testDebugUnitTest` | Unit tests |
| `.\dev.ps1 recordRoborazziDebug` | Redraws the images in `app/src/test/screenshots` |
| `.\dev.ps1 verifyRoborazziDebug` | Fails if a screen no longer matches its image |
| `.\dev.ps1 lintDebug` | Android lint |
| `.\release.ps1 -Notes "..."` | APK and `update.json` for a GitHub release, in `release` |
| `.\firebase.ps1 test` | Security rules tests in the local emulator |
| `.\firebase.ps1 phones` | Two complete installations talking through the local emulator |

## Status

Version 0.4.0 connects two phones: Google sign-in, pairing by QR code or link, and end-to-end encrypted messages, photos, memories and moods. It runs on the free Firebase plan, so messages travel while the app is open and there are no push notifications or videos yet. Uninstalling the app loses its copy of the chat.

## Third-party assets

- Figtree font: SIL Open Font License, see `licenses/Figtree-OFL.txt`
- Material Symbols icons by Google: Apache License 2.0
