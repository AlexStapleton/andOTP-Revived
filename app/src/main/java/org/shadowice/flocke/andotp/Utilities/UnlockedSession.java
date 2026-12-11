/*
 * Copyright (C) 2026 andOTP-Revived contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package org.shadowice.flocke.andotp.Utilities;

import javax.crypto.SecretKey;

/**
 * Holds the database key of the current, unlocked session in memory only.
 *
 * The key used to travel between activities in Intent extras and saved-instance Bundles. Android
 * persists both and hands them back after it kills the process in the background, so a restored
 * screen could show the accounts (or export a backup) without asking for the PIN or password.
 * A static field does not survive process death: after a restart the session is locked again and
 * the user has to authenticate.
 */
public final class UnlockedSession {
    private static volatile SecretKey encryptionKey = null;

    private UnlockedSession() {}

    /** The key of the unlocked session, or null if the app is locked or the process was restarted. */
    public static SecretKey getEncryptionKey() {
        return encryptionKey;
    }

    public static boolean isUnlocked() {
        return encryptionKey != null;
    }

    public static void unlock(SecretKey key) {
        encryptionKey = key;
    }

    public static void lock() {
        encryptionKey = null;
    }
}
