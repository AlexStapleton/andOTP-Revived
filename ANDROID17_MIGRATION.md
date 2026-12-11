# andOTP-Revived: Android 17 update

This document records what was changed to bring andOTP 0.9.0.1 (last upstream release, December 2020,
targeting Android 11 / API 30) up to Android 17 (API 37), why, and how to move your accounts from
the old app to this build.

* Version: `0.9.1-revived` (versionCode 40)
* Application ID: `org.shadowice.flocke.andotp.revived` (debug builds: `...revived.dev`)
* compileSdk / targetSdk: **37** (Android 17), minSdk: **26** (Android 8.0)

---

## 1. Moving your accounts from the old andOTP to this build

The old app keeps its accounts in a database encrypted with a key held in the old phone's Android
KeyStore. That key can never leave the old phone, so **a backup file is the only way to move your
accounts**. The recommended format is the **encrypted backup (`.json.aes`)**: it is password
protected and needs no other apps.

On the **old phone** (old andOTP):

1. **Check the backup password first.** Open **Settings → Backup → Backup password**. If a password
   is set there, the app encrypts backups with it *without asking*. Make sure you know it, or set a
   new one you will remember. If none is set, the app will ask for one in step 3.
2. Go to **Menu (⋮) → Backup** and set **Backup type: Encrypted**.
3. Tap **Create backup**, enter a password if asked, and save the `otp_accounts_<date>.json.aes`
   file somewhere you can reach from the new phone (USB cable, your own cloud drive, etc.).
4. Keep the old phone and the old app untouched until the codes on the new phone are verified.

On the **new phone** (Android 17):

1. Install the APK of this build (see section 5). It has a different app ID than the official
   andOTP, so it can also be installed next to it on the same phone, e.g. for a trial run.
2. Go through the first-run setup (choose encryption and lock method).
3. Go to **Menu (⋮) → Backup**, set **Backup type: Encrypted**, tap **Restore backup**, pick the
   `.json.aes` file and enter the backup password. (If you set a backup password in this app's
   settings, it is used without asking, so it must be the same one.)
4. **Verify**: compare a few of the codes shown on the new phone with the old phone at the same
   moment. They must match. Only then remove the old app / reset the old phone.
5. Delete the backup file from any shared or cloud location once you are done, or keep it in a safe
   place as a backup.

Plain-text (`.json`) and OpenPGP (`.json.gpg`) backups can be restored as well. The plain-text file
contains all your secrets unencrypted, so avoid leaving it on shared storage.

### What has been verified about the import

`app/src/test/java/org/shadowice/flocke/andotp/Utilities/BackupCompatibilityTest.java` runs the
exact restore code path of the app (`BackupHelper.decryptBackup()` →
`DatabaseHelper.stringToEntries()` → `Entry(JSONObject)`) against backup files that were generated
by an **independent Python implementation** of the 0.9.0.1 file format
(`tools/generate_legacy_backup_fixtures.py`). The tests cover:

* the current encrypted format and the pre-0.6.3 "old" encrypted format, plus plain-text backups;
* TOTP (SHA1/SHA256/SHA512, 8 digits, non-default period), HOTP (counter preserved), Steam, a
  minimal entry from very old versions, tags with non-ASCII characters, thumbnails, usage stats;
* the generated codes against the RFC 6238 / RFC 4226 test vectors;
* wrong passwords and tampered files are rejected by the GCM authentication;
* backups written by this build use the same format (also checked manually in the other direction:
  a backup written by this build decrypts with the independent Python implementation).

Run them with `./gradlew test`.

---

## 2. Decisions

| Decision | Choice | Why |
|---|---|---|
| Application ID | `org.shadowice.flocke.andotp.revived` | This build is signed with a different key than the official andOTP, so it can never update it anyway. A separate ID lets both be installed side by side (useful to test the migration on one phone) and stops F-Droid/Play from offering the official app as an "update". The Java package (`namespace`) is unchanged. |
| minSdk | 26 (Android 8.0) | Current AndroidX/Material require 21+. 26 covers practically all phones still in use and makes notification channels, autofill APIs and the modern KeyStore API always available. |
| Build tools | Android Gradle Plugin 9.5.3, Gradle 9.6.1, Java 17 | Compiling against API 37 needs AGP 8.9+; 9.5.3 is the current stable release and needs Gradle 9.6+. |
| Repositories | `google()`, `mavenCentral()`, `jitpack.io` (OpenPGP API only) | jcenter has been shut down. jitpack is restricted to the one artifact only it hosts. |
| `material-intro` library | Replaced by a small in-app implementation (`Intro/` package) | It was only ever published on jcenter and is no longer downloadable. It also predates edge-to-edge and predictive back. Only the API andOTP used was re-implemented. |
| `expandable-layout` library | Replaced by a `LinearLayout` + `TransitionManager` | Same reason (jcenter-only). Used for one collapsible "advanced" section. |
| Jetifier | Disabled | All remaining dependencies are AndroidX-native. |
| Backup file format | **Unchanged** | It is the migration path. Guarded by the tests above. |
| AES-GCM parameters | Now passed explicitly as `GCMParameterSpec(128, iv)`, PBKDF2 keys typed as `AES` | The old code relied on Android's crypto provider accepting an `IvParameterSpec` for GCM (defaulting to a 128 bit tag) and a raw PBKDF2 key for AES. The bytes on disk are identical; it just no longer depends on provider leniency (the standard JDK provider rejects both, which the unit tests uncovered). |
| Intro navigation | Buttons only (no swiping); system back goes to the previous slide and never leaves the setup | Matches the old intent (leaving the intro half-way left the app uninitialized) and works with predictive back. |
| Intro after recreation | Starts over at slide 1 | The slides are created with constructor arguments and reference each other, so they cannot be restored by Android. Rotation, resizing and folding no longer recreate the screen (handled via `configChanges`), so this only happens after e.g. a system-initiated process death or a theme/language change during setup. Previously this would have crashed. |

---

## 3. Changes by Android requirement

### Build / toolchain
* AGP 4.1.3 → 9.5.3, Gradle 6.5 → 9.6.1, Java 8 → 17, `compileSdk`/`targetSdk` 30 → 37,
  `minSdk` 22 → 26 (`build.gradle`, `app/build.gradle`, `settings.gradle`, `gradle/wrapper/`).
* `package` attribute moved from the manifest to `namespace` (required since AGP 8).
* Resource IDs are no longer compile-time constants (AGP 8): `switch` on `R.id` replaced with `if`
  in `CredentialsPreference` and `PasswordEncryptedPreference`.
* Unused build features removed (`dataBinding`; it was enabled but never used).
* Dependencies updated (AppCompat 1.7.1, Material 1.13.0, Lifecycle 2.10.0, zxing-android-embedded
  4.3.0, speed-dial 3.3.0, ...). `legacy-support-v4` and `androidx.media` dropped; what the app
  actually used from them (`documentfile`, `fragment`) is now declared directly.
* `proguard-android.txt` → `proguard-android-optimize.txt` (the former is rejected by AGP 9).
* 0.9.2: R8 code and resource shrinking enabled for release builds (APK 9.1 MB → about 4.9 MB),
  without obfuscation; keep rules in `app/proguard-rules.pro` and `res/raw/keep.xml`. Core library
  desugaring removed (everything it provided is part of API 26).

### Android 12 (API 31)
* `android:exported` declared on every component with an intent filter. The two backup broadcast
  receivers stay exported on purpose (automation apps such as Tasker trigger them; they are off
  unless enabled in the settings).

### Android 13 (API 33)
* `POST_NOTIFICATIONS` permission declared, and requested when the backup broadcasts are enabled in
  the settings (their result is reported as a notification; without the permission the backups
  still run, just silently).
* Copied OTP codes are flagged as sensitive (`ClipDescription.EXTRA_IS_SENSITIVE`), so the
  clipboard preview does not show them.

### Android 14 (API 34)
* The dynamically registered screen-off receiver is registered as `RECEIVER_NOT_EXPORTED`.
* OpenPGP: the PendingIntent from the PGP provider (e.g. OpenKeychain) is launched with an explicit
  background-activity-start opt-in (`ALLOW_IF_VISIBLE` on Android 16+, `ALLOWED` on 14/15).
  Without it Android 14+ blocks the provider's password/key dialog. Android 17 hardened this
  further for `IntentSender`s.

### Android 15 (API 35) — edge-to-edge
* Apps targeting 35+ are always drawn edge-to-edge, and Android 16 removed the opt-out.
  `ThemedActivity` enables edge-to-edge on all versions for a consistent look: light status bar
  icons over the green toolbar, and navigation bar icons following the light/dark theme. The root
  `CoordinatorLayout`s already use `fitsSystemWindows` and now draw the dark green behind the status
  bar; display cutouts (notches in landscape) are handled in `ThemedActivity`. The intro applies
  its own insets, including the keyboard.
* `Window.setNavigationBarColor()` (ignored on Android 15+) removed.

### Android 16 (API 36) — predictive back
* `onBackPressed()` is no longer called and `KEYCODE_BACK` is no longer delivered. Migrated to
  `OnBackPressedCallback`:
  * `SettingsActivity`, `BackupActivity`: back is still blocked while an operation is in progress.
  * `AuthenticateActivity`: back still cancels the authentication.
  * `MainActivity`: back closes the "+" speed-dial menu / tags drawer first (callback only enabled
    while one is open, so the system back animation is kept otherwise).
  * `AboutActivity`: override removed (it only did the default).
  * Intro: see above.
* Large screens (smallest width ≥ 600 dp): orientation locks are ignored. The intro's portrait lock
  was removed, and `MainActivity`/intro handle size changes (`smallestScreenSize` added to
  `configChanges`).

### Android 17 (API 37)
Reviewed against the official list of behavior changes for apps targeting API 37
(<https://developer.android.com/about/versions/17/behavior-changes-17>) and for all apps
(<https://developer.android.com/about/versions/17/behavior-changes-all>):
* Large-screen orientation/resizability: the API 36 opt-out is gone. Handled as above.
* Background activity launch hardening for `IntentSender`: handled (OpenPGP, above).
* Not applicable to andOTP: widget RemoteViews limits, lock-free MessageQueue (no reflection on it),
  `static final` reflection, local network permission (no networking), SMS OTP protection (does not
  read SMS), certificate transparency/ECH (no networking), native code loading (no native libraries;
  this also means the 16 KB page size requirement does not apply), Contacts provider, background
  audio, Bluetooth, KeyStore key limits (one key is used).

### Package visibility (Android 11+, pre-existing bug)
* "Send keystrokes" (e.g. to KDE Connect) checks `resolveActivity()` first, which returns null on
  Android 11+ unless the intent is declared in `<queries>`. The feature silently did nothing; the
  query was added. Also added a query for any OpenPGP provider, not just OpenKeychain.

---

## 4. Verification status

**0.9.1 on device (Android 17):** the encrypted backup from andOTP 0.9.0.1 restored all accounts,
and a generated code was used successfully to log in. The rest of the checklist below still
applies to every new build, in particular to 0.9.2, the first build with R8 shrinking.

Done in the build environment:
* `./gradlew assembleDebug assembleRelease`: all four variants (fdroid/play × debug/release) build
  against API 37.
* `./gradlew test`: 8/8 backup compatibility tests pass (both flavors).
* `./gradlew lint`: no errors (one false positive on the standard `takePersistableUriPermission`
  pattern is suppressed with `@SuppressLint` and a comment). Warnings remain, mostly unused
  resources and deprecations that are listed in section 6.
* APK inspection: `targetSdkVersion 37`, `minSdkVersion 26`, no native libraries, merged manifest
  declares `exported` on all components with intent filters.

**Not done** (no Android device or emulator was available; the build machine has no KVM). Please
check on the Android 17 phone before relying on it:
1. First-run setup: all slides, back gesture on each slide, password/PIN validation, finish.
2. Restore the encrypted backup from the old app, compare codes with the old phone.
3. Add an account by QR scan and by manual entry (open/close the "advanced" section).
4. Back gesture with the "+" menu open and with the tags drawer open (should close them, not exit).
5. Settings: change something, press back; Backups: create an encrypted backup and restore it.
6. Lock/unlock with password/PIN and with device credentials; screenshot blocking if enabled.
7. Rotate the phone (and on a tablet/foldable: resize) on the main screen and during setup.
8. Light and dark theme: status/navigation bar icons readable, no content under the bars.

---

## 5. Building and installing

Requirements: JDK 17+ and the Android SDK (platform `android-37.0`, build-tools 37). Gradle is
downloaded by the wrapper.

```bash
./gradlew assembleFdroidRelease   # or assembleFdroidDebug
```

On Windows, `scripts\release.ps1` runs the tests, builds, aligns, signs (apksigner asks for the
keystore password) and verifies the result, including that it is signed with the expected release
certificate. The signed APK ends up in `release\`. GitHub Actions (`.github/workflows/build.yml`)
builds and tests every push.

Release APKs are unsigned. Sign them with your own key (`apksigner`), or install a debug build
(`app/build/outputs/apk/fdroid/debug/app-fdroid-debug.apk`, signed with the local debug key). Keep
using the same signing key for future updates, otherwise Android will refuse to update the app and
you would have to go through a backup/restore again.

---

## 6. Fixed in 0.9.2

* Android Auto Backup / device-to-device transfer: with `fullBackupOnly="true"` Android only calls
  `onFullBackup()`, so the "Android sync" toggle (checked in the key/value `onBackup()`) had no
  effect and the whole data directory was copied, including KeyStore-encrypted data that is useless
  on another device. `BackupAgent.onFullBackup()` now backs up nothing unless sync is enabled and
  the database is password-encrypted, and then only the preferences and the database.
* Turkish/Azerbaijani locale: `toUpperCase()`/`toLowerCase()` without a locale turned `i` into the
  dotted `İ` (Base32 secrets: wrong codes; enum names in the settings: crashes or lost settings).
  Internal conversions now use `Locale.ROOT` (`LocaleIndependenceTest`).
* Backup broadcast receivers use `goAsync()`, so the backup finishes even if the app was only
  started for the broadcast (Android 14+ freezes such processes after `onReceive()`).
* About screen: since AGP 8 R classes are not transitive, so the license and component definitions
  of aboutlibraries were missing from `R.string`; both R classes are passed now.
* Notification small icon was the adaptive launcher icon (blank square); now a monochrome vector.
* Copied codes can be removed from the clipboard automatically (default after 1 minute). While the
  app is in the background Android does not let it read the clipboard, so it clears it without
  checking whether something else was copied in the meantime.

## 6b. Fixed in 0.9.3

Found in a code audit; all are pre-existing andOTP issues.

* Lock bypass: the "authentication required" check only ran when the activity was created without
  saved state, so after Android killed the process in the background, a restore from Recents skipped
  it (KeyStore encryption then loaded the key without asking). Backup and Settings also received
  the raw database key in Intent extras, which Android keeps for Recents. The key now lives only in
  memory (`UnlockedSession`): after a process restart the app is locked, and Backup/Settings close
  themselves if there is no unlocked session.
* Data loss: `DatabaseHelper.loadDatabase` returned an empty list for any error, and the next save
  replaced the database with it. It now returns `null` for an existing but unreadable database, and
  every caller refuses to save, back up, merge or re-encrypt in that case. `FileHelper` writes to a
  temporary file and renames it, so the database is never left half-written.
* Entry validation: secrets are checked against the Base32 alphabet (spaces, dashes and lowercase
  allowed) instead of commons-codec silently dropping unknown characters; empty secrets, periods
  below 1 and digit counts outside 1–10 are rejected for QR codes, links and backups.
* Restores parse entry by entry (`DatabaseHelper.parseEntries`) and report skipped entries.
* Backup files are opened with `"wt"` and truncated, since `"w"` does not truncate on every
  storage provider.

## 7. Known limitations and possible follow-ups

These still work on Android 17 but use deprecated APIs or are pre-existing behaviour, and were left
alone to keep this change focused:
* `startActivityForResult`/`onActivityResult` (deprecated, still functional) → Activity Result API.
* Framework `android.preference.*` (deprecated since API 29) → AndroidX Preference.
* Device-credential lock uses `KeyguardManager.createConfirmDeviceCredentialIntent` (deprecated)
  → `BiometricPrompt`.
* In-app language switching uses `Resources.updateConfiguration` (deprecated) → per-app language
  API (`localeConfig`).
* Automation apps that sent the backup broadcasts to the official app must target the new package
  `org.shadowice.flocke.andotp.revived`.
* Static launcher shortcuts use implicit intents (unchanged). If the official andOTP is installed
  on the same phone, a shortcut may show an app chooser.
* Three new strings (`intro_button_back/next/finish`, accessibility labels) are English only.
* `.travis.yml` is obsolete (Travis CI no longer serves open-source projects); there is no CI.
