# Google Play submission checklist – File Cloner

## Before you build
1. Change `applicationId` / `namespace` in `app/build.gradle.kts` (and the Kotlin package) to an ID you own, e.g. `com.yourname.filecloner`. It cannot change after publishing.
2. Keep `targetSdk = 36`. Play requires Android 16 (API 36) for new apps and updates from **31 Aug 2026** (see https://developer.android.com/google/play/requirements/target-sdk).
3. Create an upload keystore (Android Studio: Build > Generate Signed App Bundle) and enrol in **Play App Signing**.
4. Build a release **.aab** (Android App Bundle), not an APK.

## Already handled in the code
- **No permissions at all.** Files are picked and saved through the system file picker (Storage Access Framework). No `READ/WRITE_EXTERNAL_STORAGE`, no `MANAGE_EXTERNAL_STORAGE` (which Play heavily restricts), no `INTERNET`, no `QUERY_ALL_PACKAGES`.
- Cloud upload uses the standard Android share sheet to hand the file to the user's own Drive/OneDrive/Dropbox app. No cloud SDKs, no OAuth, no credentials stored by the app.
- No native code, so the 16 KB page-size requirement is met automatically.
- `allowBackup="false"`, `FileProvider` not exported, release build uses R8 shrinking.
- Edge-to-edge UI, adaptive + monochrome icon.

## Play Console steps
1. **Privacy policy URL** (required): host `PRIVACY_POLICY.md` (fill the placeholders) on a public web page, e.g. GitHub Pages.
2. **Data safety form**: for this build answer "No data collected" and "No data shared". Re-answer if you ever add analytics, ads or network features.
3. **App content**: category "Tools", complete the content rating questionnaire, declare ads = No, target audience 18+ / not for children.
4. **Store listing**: title, short + full description, 512x512 icon, 1024x500 feature graphic, at least 2 phone screenshots. Describe real functionality only (Play's metadata and spam policies reject keyword stuffing and misleading claims).
5. **Branding**: don't use the Google Drive, OneDrive, Dropbox or iCloud logos or names in your app name or icon. Naming them in the description ("works with") is fine; if you add their logos in the UI, follow each brand's guidelines.
6. **Testing**: personal developer accounts created recently may need a closed test with a minimum number of testers for 14 days before production access. Check the current numbers in Play Console.
7. Upload the .aab to Internal testing first, check the pre-launch report, then promote.

## Policy notes for this kind of app
- Add to the listing: "Only copy files you own or have permission to copy."
- Large copy counts of large files make big ZIPs. The app streams them so memory stays low, but the destination needs enough space.

## iCloud
iCloud Drive has no Android app and Apple provides no Android share target, so a direct "upload to iCloud" button isn't possible. Users can save the ZIP and upload it at icloud.com in a browser. The app's "Other apps…" option can also reach any other installed storage app. Don't claim iCloud support in the Play listing.
