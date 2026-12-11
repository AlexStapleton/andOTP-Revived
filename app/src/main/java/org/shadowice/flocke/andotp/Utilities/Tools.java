/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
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

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.PersistableBundle;
import android.content.ClipDescription;
import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.shadowice.flocke.andotp.R;

import java.text.DateFormat;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class Tools {
    /* Checks if external storage is available for read and write */
    public static boolean isExternalStorageWritable() {
        String state = Environment.getExternalStorageState();
        return Environment.MEDIA_MOUNTED.equals(state);
    }

    /* Checks if external storage is available to at least read */
    public static boolean isExternalStorageReadable() {
        String state = Environment.getExternalStorageState();
        return Environment.MEDIA_MOUNTED.equals(state) || Environment.MEDIA_MOUNTED_READ_ONLY.equals(state);
    }

    /* Get a color based on the current theme */
    public static int getThemeColor(Context context, int colorAttr) {
        Resources.Theme theme = context.getTheme();
        TypedArray arr = theme.obtainStyledAttributes(new int[]{colorAttr});

        int colorValue = arr.getColor(0, -1);
        arr.recycle();

        return colorValue;
    }

    public static int getThemeResource(Context context, int styleAttr) {
        Resources.Theme theme = context.getTheme();
        TypedArray arr = theme.obtainStyledAttributes(new int[]{styleAttr});

        int styleValue = arr.getResourceId(0, -1);
        arr.recycle();

        return styleValue;
    }

    /* Create a ColorFilter based on the current theme */
    public static ColorFilter getThemeColorFilter(Context context, int colorAttr) {
        return new PorterDuffColorFilter(getThemeColor(context, colorAttr), PorterDuff.Mode.SRC_IN);
    }

    public static Locale getSystemLocale() {
        return Resources.getSystem().getConfiguration().getLocales().get(0);
    }

    public static String formatTokenString(int token, int digits) {
        NumberFormat numberFormat = NumberFormat.getInstance(Locale.ENGLISH);
        numberFormat.setMinimumIntegerDigits(digits);
        numberFormat.setGroupingUsed(false);

        return numberFormat.format(token);
    }

    public static String formatToken(String s, int chunkSize) {
        if (chunkSize ==0 || s == null)
            return s;

        StringBuilder ret = new StringBuilder();
        int index = s.length();
        while (index > 0) {
            ret.insert(0, s.substring(Math.max(index - chunkSize, 0), index));
            ret.insert(0, " ");
            index = index - chunkSize;
        }
        return ret.toString().trim();
    }

    public static String getDateTimeString() {
        DateFormat df = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ENGLISH);
        Date now = Calendar.getInstance().getTime();
        return df.format(now);
    }

    public static void copyToClipboard(Context context, String text) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText(context.getString(R.string.label_clipboard_content), text);

        // Android 13+ shows a preview of copied text; mark OTP codes as sensitive so they are hidden
        PersistableBundle extras = new PersistableBundle();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        else
            extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
        clip.getDescription().setExtras(extras);

        clipboard.setPrimaryClip(clip);
        scheduleClipboardClear(context.getApplicationContext(), text, new Settings(context).getClearClipboardDelay());

        Toast.makeText(context, R.string.toast_copied_to_clipboard, Toast.LENGTH_LONG).show();
    }

    // Created on first use, so this class can still be loaded outside Android (JVM unit tests)
    private static Handler clipboardHandler = null;
    private static Runnable pendingClipboardClear = null;

    /**
     * Remove a copied OTP from the clipboard after the delay set in the settings (0 = never), so it
     * cannot be read later by other apps or keyboards. Copying again restarts the timer.
     *
     * Apps in the background cannot read the clipboard (Android 10+), so the content can only be
     * compared when andOTP is in the foreground; otherwise it is cleared without checking.
     */
    private static void scheduleClipboardClear(Context appContext, String text, int delaySeconds) {
        if (clipboardHandler == null)
            clipboardHandler = new Handler(Looper.getMainLooper());

        if (pendingClipboardClear != null)
            clipboardHandler.removeCallbacks(pendingClipboardClear);
        pendingClipboardClear = null;

        if (delaySeconds <= 0)
            return;

        pendingClipboardClear = () -> {
            pendingClipboardClear = null;
            ClipboardManager clipboard = appContext.getSystemService(ClipboardManager.class);
            if (clipboard == null)
                return;

            ClipData current = null;
            try {
                current = clipboard.getPrimaryClip();
            } catch (SecurityException ignored) {
            }

            // Something else was copied since: leave it alone
            if (current != null && current.getItemCount() > 0) {
                CharSequence currentText = current.getItemAt(0).getText();
                if (currentText == null || !text.contentEquals(currentText))
                    return;
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                clipboard.clearPrimaryClip();
            else
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
        };
        clipboardHandler.postDelayed(pendingClipboardClear, delaySeconds * 1000L);
    }
}
