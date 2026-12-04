# Build and install — beginner guide

You never need Android Studio. GitHub builds the app for you in the cloud.

## 1. How a build starts
A build runs automatically when app code changes on the `main` branch.
To start one yourself:
1. Open your repository on GitHub: `https://github.com/tankim-prio/Vokal-TTS`
2. Click the **Actions** tab (top of the page).
3. On the left, click **Android build**.
4. On the right, click **Run workflow** → keep branch `main` → click the green **Run workflow** button.

## 2. Download the APK
1. In the **Actions** tab, click the newest run that has a **green tick ✅**.
   (A red ❌ means the build failed — nothing to download; Claude fixes it next session.)
2. Scroll down to **Artifacts**.
3. Click **vokal-tts-debug-apk** — a `.zip` file downloads.
4. Open the zip. Inside is `app-debug.apk`.

Artifacts are kept for **7 days** to save free storage. You can always run a new build.

## 3. Put the APK on your phone
Pick one:
- Download it **directly on the phone**: open GitHub in the phone browser (signed in), repeat step 2, then open the zip with the Files app.
- Or from the PC: connect the phone with a USB cable, choose **File transfer**, copy `app-debug.apk` into the phone's **Download** folder.
- Or upload it to your own Google Drive and open it on the phone.

## 4. Install it
1. On the phone, open **Files** → **Downloads** → tap `app-debug.apk`.
2. Android will say installing unknown apps is blocked for this app (e.g. Files or Chrome).
   Tap **Settings** → switch on **Allow from this source** **only for that one app** → go back.
3. Tap **Install**. If Google Play Protect warns that the app is unknown, choose **Install anyway / More details → Install anyway**.
   This warning appears because this test build is not from the Play Store — it is your own app.
4. After installing, you may switch **Allow from this source** off again.

You never need to disable Android security for the whole phone.

## 5. Updating
Installing a newer debug APK over the old one keeps your data, **as long as it is built by the same
GitHub workflow signing key**. Note: debug builds are signed with a temporary debug key that GitHub
creates fresh on each runner, so Android may refuse to update ("App not installed — package conflicts").
If that happens: uninstall Vokal TTS first, then install the new APK. (This deletes test data. A
permanent, private signing key will be set up before real voice data matters — planned before guided recording ships.)

## 6. Something went wrong?
Send Claude: the phone model, Android version, what you tapped, and what happened (a screenshot is fine).
Never send voice recordings.

## Technical details
- Workflow file: `.github/workflows/android-build.yml`
- Runner: `ubuntu-latest` (standard, free). JDK 17. Gradle wrapper (validated each run).
- Commands: `./gradlew :core:domain:test testDebugUnitTest assembleDebug lintDebug`
- Release AAB + signing: planned before any public release, using GitHub encrypted secrets.
