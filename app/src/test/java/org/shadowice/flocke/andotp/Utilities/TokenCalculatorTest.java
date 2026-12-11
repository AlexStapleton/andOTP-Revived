package org.shadowice.flocke.andotp.Utilities;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

/** Test vectors from RFC 4226 (HOTP, Appendix D) and RFC 6238 (TOTP, Appendix B). */
public class TokenCalculatorTest {
    private static final byte[] SEED_SHA1 = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SEED_SHA256 = "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SEED_SHA512 = "1234567890123456789012345678901234567890123456789012345678901234".getBytes(StandardCharsets.US_ASCII);

    @Test
    public void hotpMatchesRfc4226() {
        int[] expected = { 755224, 287082, 359152, 969429, 338314, 254676, 287922, 162583, 399871, 520489 };

        // With a period of 1 second, the TOTP counter is the time itself: plain HOTP
        for (int counter = 0; counter < expected.length; counter++)
            assertEquals("counter " + counter, expected[counter],
                    TokenCalculator.TOTP_RFC6238(SEED_SHA1, 1, counter, 6, TokenCalculator.HashAlgorithm.SHA1));
    }

    @Test
    public void totpMatchesRfc6238() {
        long[] times = { 59L, 1111111109L, 1111111111L, 1234567890L, 2000000000L, 20000000000L };
        int[] sha1 = { 94287082, 7081804, 14050471, 89005924, 69279037, 65353130 };
        int[] sha256 = { 46119246, 68084774, 67062674, 91819424, 90698825, 77737706 };
        int[] sha512 = { 90693936, 25091201, 99943326, 93441116, 38618901, 47863826 };

        for (int i = 0; i < times.length; i++) {
            assertEquals("SHA1 @" + times[i], sha1[i], TokenCalculator.TOTP_RFC6238(SEED_SHA1, 30, times[i], 8, TokenCalculator.HashAlgorithm.SHA1));
            assertEquals("SHA256 @" + times[i], sha256[i], TokenCalculator.TOTP_RFC6238(SEED_SHA256, 30, times[i], 8, TokenCalculator.HashAlgorithm.SHA256));
            assertEquals("SHA512 @" + times[i], sha512[i], TokenCalculator.TOTP_RFC6238(SEED_SHA512, 30, times[i], 8, TokenCalculator.HashAlgorithm.SHA512));
        }
    }
}
