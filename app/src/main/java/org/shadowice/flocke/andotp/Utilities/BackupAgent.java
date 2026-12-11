/*
 * Copyright (C) 2018 Jakob Nixdorf
 * Copyright (C) 2018 Richy HBM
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

import android.app.backup.BackupAgentHelper;
import android.app.backup.BackupDataInput;
import android.app.backup.BackupDataOutput;
import android.app.backup.FileBackupHelper;
import android.app.backup.FullBackupDataOutput;
import android.app.backup.SharedPreferencesBackupHelper;
import android.os.ParcelFileDescriptor;
import android.util.Log;


import java.io.File;
import java.io.IOException;

public class BackupAgent extends BackupAgentHelper {
    static final String PREFS_BACKUP_KEY = "prefs";
    static final String FILES_BACKUP_KEY = "files";

    // PreferenceManager.getDefaultSharedPreferencesName is only available in API > 24, this is its implementation
    String getDefaultSharedPreferencesName() {
        return getPackageName() + "_preferences";
    }

    @Override
    public void onBackup(ParcelFileDescriptor oldState, BackupDataOutput data, ParcelFileDescriptor newState) throws IOException {
        Settings settings = new Settings(this);
        StringBuilder stringBuilder = new StringBuilder("onBackup called with the backup service set to ");
        stringBuilder.append(settings.getAndroidBackupServiceEnabled() ? "enabled" : "disabled");

        if(settings.getAndroidBackupServiceEnabled()) {
            synchronized (DatabaseHelper.DatabaseFileLock) {
                stringBuilder.append(" calling parent onBackup");
                super.onBackup(oldState, data, newState);
            }
        }
        Log.d(BackupAgent.class.getSimpleName(), stringBuilder.toString());
    }

    /**
     * Cloud backups and device-to-device transfers. Because the manifest sets fullBackupOnly, Android
     * (6.0+) only ever calls this method, never the key/value {@link #onBackup}, so the "Android sync"
     * setting has to be enforced here. The default implementation copied the entire data directory
     * regardless of that setting, including databases encrypted with a KeyStore key that cannot be
     * used on another device.
     *
     * Only the files the key/value helpers above would back up are included: the preferences and the
     * (password-encrypted) database. The wrapped KeyStore key (otp.key) never leaves the device.
     */
    @Override
    public void onFullBackup(FullBackupDataOutput data) throws IOException {
        Settings settings = new Settings(this);
        boolean enabled = settings.getAndroidBackupServiceEnabled()
                && settings.getEncryption() == Constants.EncryptionType.PASSWORD;

        Log.d(BackupAgent.class.getSimpleName(), "onFullBackup called, backup " + (enabled ? "enabled" : "disabled"));

        if (!enabled)
            return;

        File prefs = new File(getDataDir(), "shared_prefs/" + getDefaultSharedPreferencesName() + ".xml");
        if (prefs.exists())
            fullBackupFile(prefs, data);

        synchronized (DatabaseHelper.DatabaseFileLock) {
            for (String name : new String[] { Constants.FILENAME_DATABASE, Constants.FILENAME_DATABASE_BACKUP }) {
                File file = new File(getFilesDir(), name);
                if (file.exists())
                    fullBackupFile(file, data);
            }
        }
    }

    @Override
    public void onRestore(BackupDataInput data, int appVersionCode, ParcelFileDescriptor newState) throws IOException {
        Settings settings = new Settings(this);
        StringBuilder stringBuilder = new StringBuilder("onRestore called with the backup service set to ");
        stringBuilder.append(settings.getAndroidBackupServiceEnabled() ? "enabled" : "disabled");

        synchronized (DatabaseHelper.DatabaseFileLock) {
            stringBuilder.append(" but restore happens regardless, calling parent onRestore");
            super.onRestore(data, appVersionCode, newState);
        }
        Log.d(BackupAgent.class.getSimpleName(), stringBuilder.toString());
    }

    @Override
    public void onCreate() {
        String prefs = getDefaultSharedPreferencesName();

        SharedPreferencesBackupHelper sharedPreferencesBackupHelper = new SharedPreferencesBackupHelper(this, prefs);
        addHelper(PREFS_BACKUP_KEY, sharedPreferencesBackupHelper);

        FileBackupHelper fileBackupHelper = new FileBackupHelper(this, Constants.FILENAME_DATABASE, Constants.FILENAME_DATABASE_BACKUP);
        addHelper(FILES_BACKUP_KEY, fileBackupHelper);
    }
}
