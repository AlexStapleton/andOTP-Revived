package org.shadowice.flocke.andotp.Tasks;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.shadowice.flocke.andotp.R;
import org.shadowice.flocke.andotp.Utilities.BackupHelper;
import org.shadowice.flocke.andotp.Utilities.Constants;
import org.shadowice.flocke.andotp.Utilities.Settings;
import org.shadowice.flocke.andotp.Utilities.StorageAccessHelper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public abstract class GenericBackupTask extends UiBasedBackgroundTask<BackupTaskResult> {
    // Backups to the default location (e.g. automatic ones) may all write to the same file. Running them
    // one after the other keeps an older backup from overwriting, or mixing with, a newer one.
    private static final ExecutorService DEFAULT_LOCATION_EXECUTOR = Executors.newSingleThreadExecutor();

    protected final Context applicationContext;
    protected final Settings settings;
    protected final Constants.BackupType type;
    protected Uri uri;

    public GenericBackupTask(Context context, @Nullable Uri uri) {
        super(BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed), uri == null ? DEFAULT_LOCATION_EXECUTOR : null);

        this.applicationContext = context.getApplicationContext();
        this.settings = new Settings(applicationContext);

        this.type = getBackupType();
        this.uri = uri;
    }

    @Override
    @NonNull
    protected BackupTaskResult doInBackground() {
        String fileName;

        if (uri == null) {
            BackupHelper.BackupFile backupFile = BackupHelper.backupFile(applicationContext, settings.getBackupLocation(), type);

            if (backupFile.file == null)
                return new BackupTaskResult(BackupTaskResult.ResultType.BACKUP,false, null, backupFile.errorMessage);

            uri = backupFile.file.getUri();
            fileName = backupFile.file.getName();
        } else {
            fileName = StorageAccessHelper.getContentFileName(applicationContext, uri);
        }

        boolean success = doBackup();

        if (success)
            return BackupTaskResult.success(BackupTaskResult.ResultType.BACKUP ,fileName);
        else
            return BackupTaskResult.failure(BackupTaskResult.ResultType.BACKUP, R.string.backup_toast_export_failed);
    }

    @NonNull
    protected abstract Constants.BackupType getBackupType();
    protected abstract boolean doBackup();
}