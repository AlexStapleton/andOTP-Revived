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

import android.content.Context;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

/**
 * Locks the {@link UnlockedSession} when the whole app goes to the background, if the user enabled
 * "relock on background".
 *
 * There is one observer for the process instead of one for each MainActivity: those were never
 * removed and kept every closed or recreated MainActivity in memory.
 */
public final class BackgroundLock implements DefaultLifecycleObserver {
    private static boolean installed = false;

    private final Settings settings;

    private BackgroundLock(Context appContext) {
        this.settings = new Settings(appContext);
    }

    @MainThread
    public static void install(Context context) {
        if (installed)
            return;

        installed = true;
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new BackgroundLock(context.getApplicationContext()));
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        if (settings.getRelockOnBackground() && settings.getAuthMethod() != Constants.AuthMethod.NONE)
            UnlockedSession.lock();
    }
}
