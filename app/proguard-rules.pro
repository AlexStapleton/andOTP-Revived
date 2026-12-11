# R8 rules for andOTP-Revived release builds.
#
# Shrinking is used to cut the APK size (mostly unused library code and resources), not to hide
# anything: andOTP is open source, and readable stack traces matter more than obfuscation.
-dontobfuscate

# The app's own code is small. Keep all of it so nothing that is looked up by name (fragments
# referenced from preference XML, tasks, receivers, the backup agent) can be removed or changed.
-keep class org.shadowice.flocke.andotp.** { *; }

# AboutActivity passes R.string.class.getFields() to aboutlibraries, which reads the
# library definitions (define_*, library_*, author_*, license_* strings) by field name.
-keepclassmembers class **.R$string { public static <fields>; }
-keep class com.mikepenz.aboutlibraries.** { *; }

# OpenPGP API: AIDL interface and Parcelables exchanged with OpenKeychain by class name.
-keep class org.openintents.openpgp.** { *; }
-keep class org.sufficientlysecure.keychain.** { *; }

# QR code scanner: activities and views are created from the manifest/layouts.
-keep class com.journeyapps.barcodescanner.** { *; }
