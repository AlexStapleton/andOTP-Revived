package org.shadowice.flocke.andotp.Database;

import static org.junit.Assert.assertArrayEquals;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.shadowice.flocke.andotp.Utilities.TokenCalculator;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Secrets are Base32 and must be upper-cased without the device language getting involved. In
 * Turkish (and Azerbaijani) "i".toUpperCase() is the dotted capital "İ", which Base32 silently
 * skips: every code of such an account would be wrong. Upstream andOTP had this bug.
 */
public class LocaleIndependenceTest {
    // Lower case on purpose, and full of 'i's
    private static final String SECRET_LOWER = "jbswy3dpehpk3pxpmfrgimzqmiqgs4ti";
    private static final String SECRET_UPPER = SECRET_LOWER.toUpperCase(Locale.ROOT);

    private Locale previous;

    @Before
    public void useTurkishLocale() {
        previous = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
    }

    @After
    public void restoreLocale() {
        Locale.setDefault(previous);
    }

    @Test
    public void secretFromBackupJsonIgnoresDeviceLocale() throws Exception {
        JSONObject json = new JSONObject()
                .put("secret", SECRET_LOWER)
                .put("issuer", "Example")
                .put("label", "user@example.com")
                .put("digits", 6)
                .put("type", "TOTP")
                .put("algorithm", "sha1")
                .put("period", 30);

        Entry fromJson = new Entry(json);
        Entry reference = new Entry(Entry.OTPType.TOTP, SECRET_UPPER, 30, 6, "Example", "user@example.com",
                TokenCalculator.HashAlgorithm.SHA1, new ArrayList<>());

        assertArrayEquals(reference.getSecret(), fromJson.getSecret());
    }

    @Test
    public void manuallyEnteredLowercaseSecretIgnoresDeviceLocale() {
        Entry lower = new Entry(Entry.OTPType.TOTP, SECRET_LOWER, 30, 6, "Example", "user",
                TokenCalculator.HashAlgorithm.SHA1, new ArrayList<>());

        Locale.setDefault(Locale.ROOT);
        Entry upper = new Entry(Entry.OTPType.TOTP, SECRET_UPPER, 30, 6, "Example", "user",
                TokenCalculator.HashAlgorithm.SHA1, new ArrayList<>());

        assertArrayEquals(upper.getSecret(), lower.getSecret());
    }
}
