package org.shadowice.flocke.andotp.Database;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.shadowice.flocke.andotp.Utilities.DatabaseHelper;

import java.nio.charset.StandardCharsets;

/** Regression tests for entries that used to give wrong codes, show 000000, or crash the app. */
public class EntryValidationTest {
    private static final byte[] HELLO = "Hello!Þ­¾ï".getBytes(StandardCharsets.ISO_8859_1);
    private static final String SECRET = "JBSWY3DPEHPK3PXP";

    @Test
    public void acceptsUsualWaysOfWritingASecret() {
        assertArrayEquals(HELLO, Entry.decodeBase32Secret(SECRET));
        assertArrayEquals(HELLO, Entry.decodeBase32Secret("jbswy3dpehpk3pxp"));
        assertArrayEquals(HELLO, Entry.decodeBase32Secret("JBSW Y3DP EHPK 3PXP"));
        assertArrayEquals(HELLO, Entry.decodeBase32Secret("JBSW-Y3DP-EHPK-3PXP"));
        assertArrayEquals(new byte[] { 'f', 'o', 'o' }, Entry.decodeBase32Secret("MZXW6==="));
        assertTrue(Entry.validateSecret("jbsw y3dp ehpk 3pxp", Entry.OTPType.TOTP));
    }

    @Test
    public void rejectsCharactersOutsideTheBase32Alphabet() {
        // commons-codec silently dropped these, giving a different secret and wrong codes
        for (String typo : new String[] { "JBSWY3DPEHPK3PX1", "JBSWY3DPEHPK3PX0", "JBSWY3DPEHPK3PX8", "JBSWY3DPEHPK3PX9", "JBSWY3DP.EHPK3PXP" }) {
            assertThrows(typo, IllegalArgumentException.class, () -> Entry.decodeBase32Secret(typo));
            assertFalse(typo, Entry.validateSecret(typo, Entry.OTPType.TOTP));
        }
    }

    @Test
    public void rejectsEmptySecrets() {
        // An empty key made every code "000000"
        for (String empty : new String[] { "", "   ", "====", " - " }) {
            assertThrows("'" + empty + "'", IllegalArgumentException.class, () -> Entry.decodeBase32Secret(empty));
            assertFalse("'" + empty + "'", Entry.validateSecret(empty, Entry.OTPType.TOTP));
        }
        assertFalse(Entry.validateSecret("", Entry.OTPType.MOTP));
    }

    private static JSONObject totp(String secret, int period, int digits) throws Exception {
        JSONObject json = new JSONObject();
        json.put("secret", secret);
        json.put("issuer", "Example");
        json.put("label", "alice");
        json.put("type", "TOTP");
        json.put("period", period);
        json.put("digits", digits);
        json.put("algorithm", "SHA1");
        return json;
    }

    @Test
    public void rejectsBackupEntriesThatCrashTheApp() {
        // period 0 divided by zero and digits < 1 took the modulo of 0, every second, on every start
        assertThrows(Exception.class, () -> new Entry(totp(SECRET, 0, 6)));
        assertThrows(Exception.class, () -> new Entry(totp(SECRET, -30, 6)));
        assertThrows(Exception.class, () -> new Entry(totp(SECRET, 30, 0)));
        assertThrows(Exception.class, () -> new Entry(totp(SECRET, 30, -1)));
        assertThrows(Exception.class, () -> new Entry(totp(SECRET, 30, 11)));
        assertThrows(Exception.class, () -> new Entry(totp("", 30, 6)));
    }

    @Test
    public void acceptsValidBackupEntries() throws Exception {
        Entry entry = new Entry(totp(SECRET, 60, 8));
        assertEquals(60, entry.getPeriod());
        assertEquals(8, entry.getDigits());
        assertArrayEquals(HELLO, entry.getSecret());
    }

    @Test
    public void oneBadEntryNoLongerDropsTheRestOfABackup() throws Exception {
        String backup = "[" + totp(SECRET, 30, 6).put("label", "first") + ","
                + totp(SECRET, 0, 6).put("label", "broken") + ","
                + totp(SECRET, 30, 6).put("label", "third") + "]";

        DatabaseHelper.ParsedEntries parsed = DatabaseHelper.parseEntries(backup);

        assertEquals(1, parsed.skipped);
        assertEquals(2, parsed.entries.size());
        assertEquals("first", parsed.entries.get(0).getLabel());
        assertEquals("third", parsed.entries.get(1).getLabel());
    }

    @Test
    public void notAListIsAnErrorNotAnEmptyBackup() {
        assertThrows(Exception.class, () -> DatabaseHelper.parseEntries("not json"));
        assertThrows(Exception.class, () -> DatabaseHelper.parseEntries("{}"));
        assertTrue(DatabaseHelper.stringToEntries("not json").isEmpty());
    }
}
