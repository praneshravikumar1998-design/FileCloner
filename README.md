# File Cloner (Android, Kotlin + Jetpack Compose)

Pick any file, choose 1–500 copies, then:
- tick the copies you want (or leave none ticked for all),
- **Download ZIP** to anywhere the file picker offers (device, Drive, OneDrive, Dropbox if installed),
- **Upload ZIP / Send selected files** to Google Drive, OneDrive, Dropbox or any other app,
- use the **⋮** menu on any single copy to download it or upload it to a cloud app.

## Build
1. Open this folder in Android Studio (Ladybug or newer). It downloads Gradle 8.11.1 and the SDK 36 platform.
2. Run on a device/emulator (Android 8.0+).
3. For release: Build > Generate Signed App Bundle. See `PLAY_STORE_CHECKLIST.md`.

## How it works
Copies are virtual. Nothing is duplicated until needed: the ZIP is streamed from the one source file, and a single copy is written only when you download or upload it. So 500 copies of a big file don't need 500x the storage.

Code: `CloneEngine.kt` (copy/ZIP logic), `CloneViewModel.kt` (state/actions), `CloneScreen.kt` (UI), `ShareHelper.kt` (cloud hand-off).
