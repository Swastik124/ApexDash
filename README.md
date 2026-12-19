# GUERRILLA 450 COMPANION (combined: Phase 1 + 2a + 2b-1)

Includes: theme/navigation/dashboard, setup wizard (HyperOS-aware), Bluetooth scan + saved devices,
experimental Tripper Wi-Fi link test. Everything else is labelled "Planned · Phase N".

## Get an installable APK (no Android Studio)
1. Create a GitHub repo and upload the CONTENTS of this folder (keep `.github/` at the repo root).
2. Open the Actions tab > "Build debug APK" > Run workflow (it also runs on every push).
3. When it finishes, download the artifact `guerrilla450-companion-debug-apk`, unzip, install the .apk.
   On the Xiaomi 17: allow "Install unknown apps" for the app you open the file with.

## Or build locally
Open in Android Studio (Ladybug+), sync, Run on an Android 12+ phone.

Not compiled in the authoring environment: if the build fails, send me the error log.
Experimental dash link: unofficial protocol; use only while parked.
