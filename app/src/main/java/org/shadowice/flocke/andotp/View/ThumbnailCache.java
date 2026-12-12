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

package org.shadowice.flocke.andotp.View;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.LruCache;

import org.shadowice.flocke.andotp.Utilities.EntryThumbnail;

/**
 * Keeps the thumbnails of the displayed entries. Without it every thumbnail was decoded and drawn again
 * each time a card was updated: every second for entries with their own timeout bar.
 *
 * Belongs to one adapter (and so one activity), because thumbnails can depend on theme and density.
 */
class ThumbnailCache {
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private final Context context;

    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(MAX_BYTES) {
        @Override
        protected int sizeOf(String key, Bitmap bitmap) {
            return bitmap.getAllocationByteCount();
        }
    };

    ThumbnailCache(Context context) {
        this.context = context;
    }

    Bitmap get(String issuer, String label, int size, EntryThumbnail.EntryThumbnails thumbnail) {
        String key = thumbnail.name() + '/' + size;

        // Default thumbnails show the first letter, on a color picked from the whole name
        if (thumbnail == EntryThumbnail.EntryThumbnails.Default)
            key += '/' + (issuer == null || issuer.isEmpty() ? label : issuer);

        Bitmap bitmap = cache.get(key);

        if (bitmap == null) {
            bitmap = EntryThumbnail.getThumbnailGraphic(context, issuer, label, size, thumbnail);

            if (bitmap != null)
                cache.put(key, bitmap);
        }

        return bitmap;
    }
}
