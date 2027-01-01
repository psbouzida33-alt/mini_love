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

## Status

Step 1 of the build plan: theme and components. The app opens on a temporary component gallery.

## Third-party assets

- Figtree font: SIL Open Font License, see `licenses/Figtree-OFL.txt`
- Material Symbols icons by Google: Apache License 2.0
