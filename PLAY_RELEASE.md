# Release to Google Play (checklist)

Rules and form wording change. Check Play Console help when a screen differs from this list.

## 1. Choose the final package name (once)
The package name is permanent on Play and changing it makes a NEW app (data is not carried over).
Save a backup file in the old app first (More > Save backup file). Then, in the project root:
`python3 tools/rename_package.py com.yourcompany.medapp`
Sync Gradle in Android Studio, build, and restore the backup file in the new app.
Also set the real app name in `strings.xml` (`app_name`).

## 2. Create the signing key (once). Back it up.
`keytool -genkeypair -v -keystore medapp-release.jks -alias medapp -keyalg RSA -keysize 2048 -validity 10000`
Create `keystore.properties` next to `settings.gradle.kts` (it is git-ignored):
```
storeFile=medapp-release.jks
storePassword=YOUR_PASSWORD
keyAlias=medapp
keyPassword=YOUR_PASSWORD
```
Keep the .jks file and the passwords safe in two places. Never commit them. Use Play App Signing when Play asks.

## 3. Build
- Test first: Android Studio > Build Variants > release, or `./gradlew assembleRelease`, install the APK, and walk the test checklist (R8 shrinking can break things that debug does not).
- Bundle for Play: `./gradlew bundleRelease` -> `app/build/outputs/bundle/release/app-release.aab`.
- Raise `versionCode` in `app/build.gradle.kts` for every upload.
- Unit tests: `./gradlew test`.

## 4. Play Console answers
- App type: App. Free. Category: Medical or Health and Fitness.
- Privacy policy: host `PRIVACY_POLICY.md` (GitHub Pages or a public page), fill in name, email and date, and paste the link.
- Data safety: the app collects and shares no user data. No data is sent off the device.
- Content rating: answer the questionnaire honestly (no violence, no user content).
- Target audience: adults (18+).
- Health apps declaration: it is a medicine reminder and counter that gives no medical advice (the app says so under More > About). Do not claim it diagnoses, treats or doses.
- Permissions the app declares:
  - Notifications (POST_NOTIFICATIONS): asked at runtime when Reminders are turned on.
  - Exact alarms (SCHEDULE_EXACT_ALARM): medicine reminders at the exact dose time.
  - Full-screen intent (USE_FULL_SCREEN_INTENT): the missed-dose alarm shown over the lock screen. Play asks you to declare the use.
  - Boot completed (RECEIVE_BOOT_COMPLETED): to set reminders again after a restart.
  If you do not want the exact-alarm and full-screen declarations, delete those two `<uses-permission>` lines in `AndroidManifest.xml` and leave Reminders off in the app (the rest of the app does not need them).
- Store listing: short description, full description, at least 2 phone screenshots (Today, Stock), a 512 px icon and a 1024 x 500 feature graphic.
- Testing: new personal developer accounts must run a closed test with a minimum number of testers for a minimum number of days before production. Check the current numbers in Play Console.

## 5. Before pressing publish
- Install the release build on the real phone. Check: add a medicine, a dose falls due, stock drops, Confirm, Count stock, backup and restore.
- Turn Reminders on, finish the Setup screen, set a dose a few minutes ahead, and check the notification and the alarm with the screen locked.
