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

package org.shadowice.flocke.andotp.Activities;

import android.app.KeyguardManager;
import android.content.Intent;

import androidx.annotation.Nullable;

import org.shadowice.flocke.andotp.R;
import org.shadowice.flocke.andotp.Utilities.Constants;
import org.shadowice.flocke.andotp.Utilities.UnlockedSession;

import javax.crypto.SecretKey;

/**
 * A screen on top of MainActivity that gives access to the accounts (backup, settings).
 *
 * If the session was locked while the screen was in the background, the user has to authenticate
 * before using it again. Results of other activities (e.g. a file picker, which also puts the app in
 * the background) are held back until then, so a backup can't be finished without authentication.
 */
public abstract class ProtectedActivity<Result> extends BackgroundTaskActivity<Result> {
    private static class PendingResult {
        final int requestCode;
        final int resultCode;
        final Intent intent;

        PendingResult(int requestCode, int resultCode, Intent intent) {
            this.requestCode = requestCode;
            this.resultCode = resultCode;
            this.intent = intent;
        }
    }

    private PendingResult pendingResult = null;
    private boolean authenticating = false;

    /** The database key this activity works with, put back into the session after authenticating. */
    @Nullable
    protected abstract SecretKey getSessionKey();

    /** Replaces onActivityResult(), only called while the session is unlocked. */
    protected abstract void onUnlockedActivityResult(int requestCode, int resultCode, @Nullable Intent intent);

    private boolean isLocked() {
        return settings.getAuthMethod() != Constants.AuthMethod.NONE && !UnlockedSession.isUnlocked();
    }

    @Override
    public void onResume() {
        super.onResume();

        if (!isFinishing() && isLocked() && !authenticating)
            authenticate();
    }

    @SuppressWarnings("deprecation")
    private void authenticate() {
        Intent authIntent;

        if (settings.getAuthMethod() == Constants.AuthMethod.DEVICE) {
            KeyguardManager km = getSystemService(KeyguardManager.class);
            authIntent = km.createConfirmDeviceCredentialIntent(getString(R.string.dialog_title_auth), getString(R.string.dialog_msg_auth));
        } else {
            authIntent = new Intent(this, AuthenticateActivity.class);
            authIntent.putExtra(Constants.EXTRA_AUTH_MESSAGE, R.string.auth_msg_authenticate);
        }

        // No device lock set up anymore: leave it to MainActivity
        if (authIntent == null) {
            finish();
            return;
        }

        authenticating = true;
        startActivityForResult(authIntent, Constants.INTENT_PROTECTED_AUTHENTICATE);
    }

    @Override
    protected final void onActivityResult(int requestCode, int resultCode, Intent intent) {
        super.onActivityResult(requestCode, resultCode, intent);

        // Closed in onCreate() because there is no session: nothing is set up to handle a result
        if (isFinishing())
            return;

        if (requestCode == Constants.INTENT_PROTECTED_AUTHENTICATE) {
            authenticating = false;

            if (resultCode != RESULT_OK) {
                // The session stays locked, so MainActivity asks again
                pendingResult = null;
                finish();
                return;
            }

            UnlockedSession.unlock(getSessionKey());

            if (pendingResult != null) {
                PendingResult result = pendingResult;
                pendingResult = null;
                onUnlockedActivityResult(result.requestCode, result.resultCode, result.intent);
            }
        } else if (isLocked()) {
            pendingResult = new PendingResult(requestCode, resultCode, intent);
        } else {
            onUnlockedActivityResult(requestCode, resultCode, intent);
        }
    }
}
