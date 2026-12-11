# andOTP-Revived - Android OTP Authenticator

[![Build](https://github.com/AlexStapleton/andOTP-Revived/actions/workflows/build.yml/badge.svg)](https://github.com/AlexStapleton/andOTP-Revived/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/AlexStapleton/andOTP-Revived)](https://github.com/AlexStapleton/andOTP-Revived/releases/latest)

![andOTP](./assets/logo.png)

andOTP-Revived is a maintained fork of [andOTP](https://github.com/andOTP/andOTP), the open-source
two-factor authentication app for Android. The original project has been unmaintained since 2022
and no longer installs or works properly on current Android versions. This fork brings it up to
date for **Android 8.0 up to Android 17**, fixes bugs, and keeps reading andOTP's backup files so
you can move your accounts over.

It implements Time-based One-time Passwords (TOTP) and HMAC-Based One-Time Passwords (HOTP).
Simply scan the QR code and login with the generated code.

## Download

**[Get the latest APK from the releases page](https://github.com/AlexStapleton/andOTP-Revived/releases/latest)**

andOTP-Revived has its own app ID (`org.shadowice.flocke.andotp.revived`), so it installs **next to**
the original andOTP instead of replacing it. Every release is signed with the same key, so updates
install over the previous version. Signing certificate SHA-256:

```
84:F9:FB:04:57:2E:BB:02:74:0B:C6:F8:81:45:E9:0B:30:C1:0A:D1:FB:61:9D:6C:DA:29:F3:E9:8F:E8:82:A9
```

You can check a downloaded APK with `apksigner verify --print-certs <file>.apk`, or with an app
such as AppVerifier. It is not (yet) available on Google Play or F-Droid; the andOTP listings there
are the old, unmaintained app.

## Moving from andOTP

Your accounts in the old app are encrypted with a key that never leaves the old phone, so a backup
file is the only way to move them:

1. In the old andOTP, check **Settings → Backup → Backup password**. If one is set, backups are
   encrypted with it without asking.
2. **Menu → Backup**: set the type to **Encrypted** and create a backup (`.json.aes`).
3. Install andOTP-Revived, go through the setup, then **Menu → Backup → Restore backup** with the
   same password.
4. Compare a few codes with the old app before you remove it.

Plain-text and OpenPGP backups can be restored as well. Details and the full list of changes are in
[ANDROID17_MIGRATION.md](ANDROID17_MIGRATION.md) and the [CHANGELOG](CHANGELOG.md).

## Credits

andOTP was created by [Jakob Nixdorf](https://github.com/flocke) and its contributors, and started
out as a fork of [OTP Authenticator](https://github.com/0xbb/otp-authenticator) by
[Bruno Bierbaumer](https://github.com/0xbb). All credit for the app goes to them; this fork keeps it
running.

## Features:

 * Free and Open-Source
 * Runs on Android 8.0 to 17 (edge-to-edge, predictive back, themed icon)
 * Requires minimal permissions
   - Camera access for QR code scanning
   - Storage access for import and export of the database
 * Encrypted storage with two backends:
   - Android KeyStore
   - Password / PIN
 * Multiple backup options:
   - Plain-text
   - Password-protected
   - OpenPGP-encrypted
 * Copied codes are hidden from the clipboard preview and removed after a configurable time
 * Sleek minimalistic Material Design with three different themes:
   - Light
   - Dark
   - Black (for OLED screens)
 * Great Usability
 * Compatible with Google Authenticator
 * Supported algorithms:
   - TOTP (Time-based One-time Passwords) as specified in [RFC 6238](https://tools.ietf.org/html/rfc6238)
   - HOTP (HMAC-based One-time Passwords) as specified in [RFC 4226](https://tools.ietf.org/html/rfc4226)

## Backups:

To keep your account information as secure as possible andOTP only stores it in
encrypted data files. A part of the encryption key used for that is stored in the
Android KeyStore system. The advantage of this approach is that the key is kept
separate from the apps data and, as a bonus, can be backed by hardware cryptography
(if your device supports this).

However, due to that separation, backups with 3rd-party apps like Titanium Backup can not
be used with andOTP. Such apps only backup the encrypted data files and not the encryption
key, which renders them useless.

**Please only use the internal backup functions provided by andOTP-Revived to backup your accounts!**
**Everything else WILL result in data loss.**

### Opening the backups on your PC:

andOTP-Revived uses the same backup format as andOTP, so these community tools still work:

 * [OpenPGP](https://openpgp.org/): OpenPGP can be used to easily decrypt the **OpenPGP-encrypted backups** on your PC.
 * [WebDecrypt](https://flocke.shadowice.org/andOTP/decrypt/): JavaScript-based decryption of the **new password-protected backup format** in the browser ([source code](https://github.com/andOTP/WebDecrypt)).
 * [andOTP-decrypt](https://github.com/asmw/andOTP-decrypt): Python script written by @asmw to decrypt the **old and new password-protected backup format** on your PC.
 * [mac2fa](https://github.com/lorenzo2897/mac2fa): Electron app for macOS that lives in your system tray and generates OTPs from an encrypted backup file.
 * [go-andotp](https://github.com/grijul/go-andotp): CLI Program written in go to encrypt/decrypt andOTP files on your PC. Decrypted files can be encrypted and imported back to andOTP.

### Automatic backups:

 * BroadcastReceivers: AndOTP supports a number of broadcasts to perform automated backups, eg. via Tasker. These will get saved to the defined backup directory. **These only work when KeyStore is used as the encryption mechanism.** The action names are unchanged, but broadcasts must now be sent to the package `org.shadowice.flocke.andotp.revived`, and Android 13+ only shows the result notification if notifications are allowed
   - **org.shadowice.flocke.andotp.broadcast.PLAIN_TEXT_BACKUP**: Perform a plain text backup. **WARNING**: This will save your 2FA tokens onto the disk in an unencrypted manner!
   - **org.shadowice.flocke.andotp.broadcast.ENCRYPTED_BACKUP**: Perform an encrypted backup of your 2FA database using the selected password in settings.

## Migration:

Coming from the original andOTP: see [Moving from andOTP](#moving-from-andotp) above. For other 2FA apps, the original project's [migration wiki page](https://github.com/andOTP/andOTP/wiki/Migration) still applies.

## Support development

andOTP-Revived is developed by [AlexStapleton](https://github.com/AlexStapleton). If the app is useful to
you, you can support its development through
**[GitHub Sponsors](https://github.com/sponsors/AlexStapleton)**. Bug reports, testing on different
devices and pull requests help just as much.

## Contribute:

 * **Bug reports and feature requests**: use the [issue tracker](https://github.com/AlexStapleton/andOTP-Revived/issues) of this repository. Please do not report problems with this fork to the original andOTP project.
 * **Building**: JDK 17+ and the Android SDK (platform 37). `./gradlew test assembleFdroidRelease`; see [ANDROID17_MIGRATION.md](ANDROID17_MIGRATION.md#5-building-and-installing).

#### Original project

Translations, discussion channels and donation links of the original andOTP (the
[Crowdin project](https://crowdin.com/project/andotp), Telegram, Matrix, XDA) belong to the upstream
project and its authors. If you want to thank them: [donate to Jakob Nixdorf](https://flocke.shadowice.org/donate.html)
(main developer) or [Richy HBM](https://richyhbm.co.uk/donate) (developer).

## Screenshots:

Screenshots of the original andOTP; andOTP-Revived looks the same.

#### Light theme:

[<img width=200 alt="Main Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity.png)
[<img width=200 alt="Settings Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity.png)
[<img width=200 alt="Backup Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity.png)

#### Dark theme:

[<img width=200 alt="Main Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity_dark.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity_dark.png)
[<img width=200 alt="Settings Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity_dark.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity_dark.png)
[<img width=200 alt="Backup Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity_dark.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity_dark.png)

#### Black theme:

[<img width=200 alt="Main Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity_black.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/main_activity_black.png)
[<img width=200 alt="Settings Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity_black.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/settings_activity_black.png)
[<img width=200 alt="Backup Activity" src="https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity_black.png">](https://raw.githubusercontent.com/flocke/andOTP/master/assets/screenshots/backup_activity_black.png)

## Acknowledgments:
#### Open-source components used:

 * [AboutLibraries](https://github.com/mikepenz/AboutLibraries)
 * [Apache Commons Codec](https://commons.apache.org/proper/commons-codec/)
 * [Floating Action Button Speed Dial](https://github.com/leinardi/FloatingActionButtonSpeedDial)
 * [MaterialProgressBar](https://github.com/DreaminginCodeZH/MaterialProgressBar)
 * [OpenPGP API library](https://github.com/open-keychain/openpgp-api)
 * [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded)
 * [Droid Sans Mono Zeromod](https://github.com/AlbertoDorado/droid-sans-mono-zeromod)

#### Code examples used:

 * [Android-ItemTouchHelper-Demo](https://github.com/iPaulPro/Android-ItemTouchHelper-Demo/tree/master/app/src/main/java/co/paulburke/android/itemtouchhelperdemo/helper)
 * [Code Parts from Google's Android Samples](https://android.googlesource.com/platform/development/+/master/samples/Vault/src/com/example/android/vault)
 * [LetterBitmap](https://stackoverflow.com/questions/23122088/colored-boxed-with-letters-a-la-gmail)
 * [DimensionConverter](https://stackoverflow.com/questions/8343971/how-to-parse-a-dimension-string-and-convert-it-to-a-dimension-value)
 * [NumberPickerPreference](https://github.com/Alobar/AndroidPreferenceTest/tree/master/alobar-preference)

#### Previously used open-source components:

 * [Expandable Layout](https://github.com/AAkira/ExpandableLayout)
 * [FABsMenu](https://github.com/jahirfiquitiva/FABsMenu)
 * [material-intro](https://github.com/heinrichreimer/material-intro) (replaced by a small built-in intro in andOTP-Revived)
 * [LicensesDialog](https://github.com/PSDev/LicensesDialog)
 * [VNTNumberPickerPreference](https://github.com/vanniktech/VNTNumberPickerPreference)

#### Previously used code examples:

 * [FloatingActionMenuAndroid](https://github.com/pmahsky/FloatingActionMenuAndroid)

## License:
```
Copyright (C) 2026 andOTP-Revived contributors
Copyright (C) 2017-2020 Jakob Nixdorf <andotp@shadowice.org>
Copyright (C) 2015 Bruno Bierbaumer

Permission is hereby granted, free of charge, to any person obtaining a copy of
this software and associated documentation files (the "Software"), to deal in the
Software without restriction, including without limitation the rights to
use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
the Software, and to permit persons to whom the Software is furnished to do so,
subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED,
INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR
PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT,
TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE
OR OTHER DEALINGS IN THE SOFTWARE.
```
