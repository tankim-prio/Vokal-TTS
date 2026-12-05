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
3. Click **vokal-tts-apk** — a `.zip` file downloads.
4. Open the zip. Inside is `app-release.apk` (a small, optimised build).
   If you only see **vokal-tts-debug-apk**, the signing key is not set up yet — see section 7.

Artifacts are kept for **7 days** to save free storage. You can always run a new build.

## 3. Put the APK on your phone
Pick one:
- Download it **directly on the phone**: open GitHub in the phone browser (signed in), repeat step 2, then open the zip with the Files app.
- Or from the PC: connect the phone with a USB cable, choose **File transfer**, copy the `.apk` into the phone's **Download** folder.
- Or upload it to your own Google Drive and open it on the phone.

## 4. Install it
1. On the phone, open **Files** → **Downloads** → tap the `.apk` file.
2. Android will say installing unknown apps is blocked for this app (e.g. Files or Chrome).
   Tap **Settings** → switch on **Allow from this source** **only for that one app** → go back.
3. Tap **Install**. If Google Play Protect warns that the app is unknown, choose **Install anyway / More details → Install anyway**.
   This warning appears because this test build is not from the Play Store — it is your own app.
4. After installing, you may switch **Allow from this source** off again.

You never need to disable Android security for the whole phone.

## 5. Updating
Every APK from **vokal-tts-apk** is signed with the same permanent key and has a higher version
number, so you simply install the new APK over the old one: tap it → **Update**. Your projects,
recordings and settings stay. You never need to uninstall.

One-time note: test builds up to version 0.3.0 were a separate "debug" app signed with temporary keys.
The new app installs **next to** it (both are called Vokal TTS). When you no longer need the old one,
long-press its icon → **Uninstall** (this deletes only the old test app's data).

## 6. Something went wrong?
Send Claude: the phone model, Android version, what you tapped, and what happened (a screenshot is fine).
Never send voice recordings.

## 7. Set up the permanent signing key (one time, about 3 minutes)
Claude gives you two values privately: **VOKAL_KEYSTORE_BASE64** (a long text) and **VOKAL_KEYSTORE_PASSWORD**.
Use a computer browser; it is easier than a phone for long text.
1. Open `https://github.com/tankim-prio/Vokal-TTS/settings/secrets/actions`
2. Click the green **New repository secret**.
3. Name: `VOKAL_KEYSTORE_BASE64` — Secret: paste the long text exactly — click **Add secret**.
4. Click **New repository secret** again.
5. Name: `VOKAL_KEYSTORE_PASSWORD` — Secret: paste the password — click **Add secret**.
6. Tell Claude "secrets added". The next build produces **vokal-tts-apk**.

Keep the key file and password Claude sent you in a private place (for example your own Google Drive),
never in the repository and never shared. Without that key no future version can update the app,
including on Google Play. GitHub keeps secrets encrypted and never shows them again, even to you.

## Technical details
- Workflow file: `.github/workflows/android-build.yml`
- Runner: `ubuntu-latest` (standard, free). JDK 17. Gradle wrapper (validated each run).
- Commands: `./gradlew :core:domain:test testDebugUnitTest assembleDebug lintDebug`
- Release AAB + signing: planned before any public release, using GitHub encrypted secrets.
