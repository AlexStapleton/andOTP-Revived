/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 * Copyright (C) 2015 Bruno Bierbaumer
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

import android.app.backup.BackupManager;
import android.content.Context;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.shadowice.flocke.andotp.Database.Entry;
import org.shadowice.flocke.andotp.R;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import javax.crypto.SecretKey;

public class DatabaseHelper {

    static final Object DatabaseFileLock = new Object();

    public static void wipeDatabase(Context context) {
        File db = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE);
        File dbBackup = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE_BACKUP);
        db.delete();
        dbBackup.delete();
    }

    private static void copyFile(File src, File dst)
        throws IOException {
        try (InputStream in = new FileInputStream(src)) {
            try (OutputStream out = new FileOutputStream(dst)) {
                byte[] buffer = new byte[1024];
                int len;
                while ((len = in.read(buffer)) > 0) {
                    out.write(buffer, 0, len);
                }
            }
        }
    }

    public static boolean backupDatabase(Context context) {
        File original = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE);
        File backup = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE_BACKUP);

        if (original.exists()) {
            try {
                copyFile(original, backup);
            } catch (IOException e) {
                return false;
            }
        }

        return true;
    }

    public static boolean restoreDatabaseBackup(Context context) {
        File original = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE);
        File backup = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE_BACKUP);

        if (backup.exists()) {
            try {
                copyFile(backup, original);
            } catch (IOException e) {
                return false;
            }
        }

        return true;
    }

    /* Database functions */
    public static boolean saveDatabase(Context context, ArrayList<Entry> entries, SecretKey encryptionKey) {
        if (encryptionKey == null) {
            Toast.makeText(context, R.string.toast_encryption_key_empty, Toast.LENGTH_LONG).show();
            return false;
        }

        if (entries == null)
            return false;

        String jsonString = entriesToString(entries);

        try {
            synchronized (DatabaseHelper.DatabaseFileLock) {
                byte[] data = EncryptionHelper.encrypt(encryptionKey, jsonString.getBytes(StandardCharsets.UTF_8));

                FileHelper.writeBytesToFile(new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE), data);
            }
        } catch (Exception error) {
            error.printStackTrace();
            return false;
        }

        BackupManager backupManager = new BackupManager(context);
        backupManager.dataChanged();

        return true;
    }

    /**
     * Loads and decrypts the account database.
     *
     * @return the accounts, an empty list if there is no database yet (first start), or
     *         <b>null</b> if a database exists but can't be read (wrong key, damaged file). Callers
     *         must not save anything after a null result: the accounts are still in the file, and
     *         saving would replace them.
     */
    public static ArrayList<Entry> loadDatabase(Context context, SecretKey encryptionKey) {
        if (encryptionKey == null) {
            Toast.makeText(context, R.string.toast_encryption_key_empty, Toast.LENGTH_LONG).show();
            return null;
        }

        synchronized (DatabaseHelper.DatabaseFileLock) {
            File database = new File(context.getFilesDir() + "/" + Constants.FILENAME_DATABASE);

            if (!database.exists())
                return new ArrayList<>();

            try {
                byte[] data = FileHelper.readFileToBytes(database);
                data = EncryptionHelper.decrypt(encryptionKey, data);

                ParsedEntries parsed = parseEntries(new String(data, StandardCharsets.UTF_8));
                if (parsed.skipped > 0)
                    android.util.Log.w("DatabaseHelper", parsed.skipped + " stored entries could not be read");

                return parsed.entries;
            } catch (Exception error) {
                error.printStackTrace();
                return null;
            }
        }
    }

    /* Conversion functions */

    public static String entriesToString(ArrayList<Entry> entries) {
        JSONArray json = new JSONArray();

        for(Entry e: entries){
            try {
                json.put(e.toJSON());
            } catch (Exception error) {
                error.printStackTrace();
            }
        }

        return json.toString();
    }

    /** The entries read from a JSON list, plus how many entries in it were invalid and skipped. */
    public static class ParsedEntries {
        public final ArrayList<Entry> entries;
        public final int skipped;

        ParsedEntries(ArrayList<Entry> entries, int skipped) {
            this.entries = entries;
            this.skipped = skipped;
        }
    }

    /**
     * Parses a JSON list of entries. An invalid entry is skipped and counted instead of ending the
     * whole parse, so one bad entry can no longer silently drop every entry after it.
     *
     * @throws JSONException if the data isn't a JSON list at all
     */
    public static ParsedEntries parseEntries(String data) throws JSONException {
        JSONArray json = new JSONArray(data);
        ArrayList<Entry> entries = new ArrayList<>();
        int skipped = 0;

        for (int i = 0; i < json.length(); i++) {
            try {
                entries.add(new Entry(json.getJSONObject(i)));
            } catch (Exception error) {
                skipped++;
                error.printStackTrace();
            }
        }

        return new ParsedEntries(entries, skipped);
    }

    public static ArrayList<Entry> stringToEntries(String data) {
        try {
            return parseEntries(data).entries;
        } catch (Exception error) {
            error.printStackTrace();
            return new ArrayList<>();
        }
    }
}