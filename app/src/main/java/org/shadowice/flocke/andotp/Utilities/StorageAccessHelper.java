package org.shadowice.flocke.andotp.Utilities;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class StorageAccessHelper {
    public static boolean saveFile(Context context, Uri file, byte[] data) {
        boolean success = true;

        // "w" doesn't truncate on every storage provider: overwriting an existing backup with a
        // shorter one left the old file's tail behind, and an encrypted backup then failed to open
        // as if the password were wrong. Ask for truncation ("wt") and also cut the file to size.
        ParcelFileDescriptor pfd;
        try {
            pfd = context.getContentResolver().openFileDescriptor(file, "wt");
        } catch (IllegalArgumentException | IOException e) {
            try {
                pfd = context.getContentResolver().openFileDescriptor(file, "w");
            } catch (Exception e2) {
                e2.printStackTrace();
                return false;
            }
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }

        if (pfd == null)
            return false;

        try (ParcelFileDescriptor descriptor = pfd;
             FileOutputStream fileOutputStream = new FileOutputStream(descriptor.getFileDescriptor())) {
            fileOutputStream.write(data);

            try {
                fileOutputStream.getChannel().truncate(data.length);
            } catch (IOException ignored) {
                // Not every provider's file descriptor supports it; "wt" already truncated
            }

            fileOutputStream.flush();
        } catch (IOException e) {
            e.printStackTrace();
            success = false;
        }

        return success;
    }

    public static String getContentFileName(Context context, Uri uri) {
        String result = null;
        if (uri.getScheme().equals("content")) {
            try (Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex >= 0)
                        result = cursor.getString(nameIndex);
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result.lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result;
    }

    public static boolean saveFile(Context context, Uri file, String data) {
        return saveFile(context, file, data.getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] loadFile(Context context, Uri file) throws IOException {
        try (InputStream inputStream = context.getContentResolver().openInputStream(file)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();

            byte[] buffer = new byte[1024];
            int count;

            while ((count = inputStream.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }

            return bytes.toByteArray();
        }
    }

    public static String loadFileString(Context context, Uri file) {
        String result = "";

        try {
            byte[] content = loadFile(context, file);
            result = new String(content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }

        return result;
    }
}
