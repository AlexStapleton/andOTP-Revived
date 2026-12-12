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

package org.shadowice.flocke.andotp.View;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;
import android.os.Handler;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.RecyclerView;

import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.LayoutInflater;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import org.shadowice.flocke.andotp.Activities.MainActivity;
import org.shadowice.flocke.andotp.Database.Entry;
import org.shadowice.flocke.andotp.Database.EntryList;
import org.shadowice.flocke.andotp.Dialogs.ManualEntryDialog;
import org.shadowice.flocke.andotp.R;
import org.shadowice.flocke.andotp.Tasks.BackupTaskResult;
import org.shadowice.flocke.andotp.Tasks.EncryptedBackupTask;
import org.shadowice.flocke.andotp.Utilities.BackupHelper;
import org.shadowice.flocke.andotp.Utilities.Constants;
import org.shadowice.flocke.andotp.Utilities.DatabaseHelper;
import org.shadowice.flocke.andotp.Utilities.EntryThumbnail;
import org.shadowice.flocke.andotp.Utilities.Settings;
import org.shadowice.flocke.andotp.Utilities.Tools;
import org.shadowice.flocke.andotp.Utilities.UIHelper;
import org.shadowice.flocke.andotp.View.ItemTouchHelper.ItemTouchHelperAdapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import javax.crypto.SecretKey;

import static org.shadowice.flocke.andotp.Utilities.Constants.SortMode;

public class EntriesCardAdapter extends RecyclerView.Adapter<EntryViewHolder>
    implements ItemTouchHelperAdapter, Filterable {
    private final Context context;
    private final Handler taskHandler;
    private EntryFilter filter;
    private final EntryList entries;
    private ArrayList<Entry> displayedEntries;
    private Callback callback;
    private List<String> tagsFilter = new ArrayList<>();

    private SecretKey encryptionKey = null;
    // Set when the database exists but couldn't be read. Saving then would overwrite the accounts
    // still in the file with whatever is in memory, so every save is refused until a load works.
    private boolean loadFailed = false;
    // Set while entries are dragged around; the new order is saved once when the drag ends
    private boolean orderChanged = false;

    private SortMode sortMode = SortMode.UNSORTED;
    private final TagsAdapter tagsFilterAdapter;
    private final Settings settings;
    private final ThumbnailCache thumbnailCache;

    private static final int ESTABLISH_PIN_MENU_INDEX = 4;

    public EntriesCardAdapter(Context context, TagsAdapter tagsFilterAdapter) {
        this.context = context;
        this.tagsFilterAdapter = tagsFilterAdapter;
        this.settings = new Settings(context);
        this.thumbnailCache = new ThumbnailCache(context);
        this.taskHandler = new Handler(Looper.getMainLooper());
        this.entries = new EntryList();

        setHasStableIds(true);
    }

    public void setEncryptionKey(SecretKey key) {
        encryptionKey = key;
    }

    public SecretKey getEncryptionKey() {
        return encryptionKey;
    }

    @Override
    public int getItemCount() {
        return displayedEntries.size();
    }

    @Override
    public long getItemId(int position) {
        return displayedEntries.get(position).getListId();
    }

    public ArrayList<Entry> getEntries() {
        return entries.getEntries();
    }

    public void saveAndRefresh(boolean auto_backup) {
        saveAndRefresh(auto_backup, RecyclerView.NO_POSITION);
    }

    public void saveAndRefresh(boolean auto_backup, int itemPos) {
        updateTagsFilter();
        entriesChanged(itemPos);
        saveEntries(auto_backup);
    }

    public void addEntry(Entry e) {
        if (entries.addEntry(e)) {
            saveAndRefresh(settings.getAutoBackupEncryptedPasswordsEnabled());
        } else {
            Toast.makeText(context, R.string.toast_entry_exists, Toast.LENGTH_LONG).show();
        }
    }

    /**
     * The entry with the given list ID, or null if it was removed. Dialogs, menus and timers must keep
     * the ID instead of a position or an Entry object: the list can be re-sorted (sorting by last or
     * most used) or reloaded (returning to the app) in the meantime.
     */
    public Entry getEntryById(long listId) {
        return entries.getEntryById(listId);
    }

    private int getDisplayPosition(long listId) {
        for (int i = 0; i < displayedEntries.size(); i++) {
            if (displayedEntries.get(i).getListId() == listId)
                return i;
        }

        return RecyclerView.NO_POSITION;
    }

    private void notifyEntryChanged(Entry entry) {
        int position = getDisplayPosition(entry.getListId());

        if (position >= 0)
            notifyItemChanged(position);
    }

    private void entriesChanged(int itemPos) {
        displayedEntries = entries.getEntriesSorted(sortMode);
        filterByTags(tagsFilter);

        if (itemPos == RecyclerView.NO_POSITION)
            notifyDataSetChanged();
        else
            notifyItemChanged(itemPos);
    }

    public void updateTagsFilter() {
        List<String> inUseTags = getTags();

        HashMap<String, Boolean> tagsHashMap = new HashMap<>();
        for(String tag: tagsFilterAdapter.getTags()) {
            if(inUseTags.contains(tag))
                tagsHashMap.put(tag, false);
        }
        for(String tag: tagsFilterAdapter.getActiveTags()) {
            if(inUseTags.contains(tag))
                tagsHashMap.put(tag, true);
        }
        for(String tag: getTags()) {
            if(inUseTags.contains(tag))
                if(!tagsHashMap.containsKey(tag))
                    tagsHashMap.put(tag, true);
        }

        tagsFilterAdapter.setTags(tagsHashMap);
        tagsFilter = tagsFilterAdapter.getActiveTags();
    }

    public void saveEntries(boolean auto_backup) {
        orderChanged = false;

        if (loadFailed) {
            Toast.makeText(context, R.string.toast_database_save_blocked, Toast.LENGTH_LONG).show();
            return;
        }

        if (!DatabaseHelper.saveDatabase(context, entries.getEntries(), encryptionKey)) {
            Toast.makeText(context, R.string.toast_database_save_failed, Toast.LENGTH_LONG).show();
            return;
        }

        if(auto_backup && BackupHelper.autoBackupType(context) == Constants.BackupType.ENCRYPTED) {
            EncryptedBackupTask task = new EncryptedBackupTask(context, entries.getEntries(), settings.getBackupPasswordEnc(), null);
            task.setCallback(this::handleTaskResult);

            task.execute();
        }
    }

    /** Saves the order of the entries if it was changed by dragging and isn't saved yet. */
    public void saveChangedOrder() {
        if (orderChanged)
            saveEntries(false);
    }

    private void handleTaskResult(BackupTaskResult result) {
        if (result.success) {
            Toast.makeText(context, R.string.backup_toast_export_success, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(context, result.messageId, Toast.LENGTH_LONG).show();
        }
    }

    public void loadEntries() {
        if (encryptionKey != null) {
            ArrayList<Entry> newEntries = DatabaseHelper.loadDatabase(context, encryptionKey);

            if (newEntries == null) {
                if (!loadFailed)
                    Toast.makeText(context, R.string.toast_database_load_failed, Toast.LENGTH_LONG).show();
                loadFailed = true;
                return;
            }

            loadFailed = false;
            entries.updateEntries(newEntries, true);
            entriesChanged(RecyclerView.NO_POSITION);
        }
    }

    public void filterByTags(List<String> tags) {
        displayedEntries = entries.getEntriesFilteredByTags(tags, settings.getNoTagsToggle(), settings.getTagFunctionality(), sortMode);
        tagsFilter = tags;

        notifyDataSetChanged();
    }

    public void updateTimeBasedTokens() {
        boolean change = false;

        // Runs every second: read the settings once, not for every entry
        boolean tapToReveal = settings.getTapToReveal();
        boolean highlightToken = settings.isHighlightTokenOptionEnabled();
        boolean individualTimeouts = settings.isShowIndividualTimeoutsEnabled();

        for (Entry e : entries.getEntries()) {
            if (e.isTimeBased()) {
                boolean cardVisible = !tapToReveal || e.isVisible();

                boolean item_changed = e.updateOTP(false);
                boolean color_changed = false;

                // Check color change only if highlighting token feature is enabled and the entry is visible
                if(highlightToken)
                    color_changed = cardVisible && e.hasColorChanged();

                change = change || item_changed || color_changed ||
                        (cardVisible && (e.hasNonDefaultPeriod() || individualTimeouts));
            }
        }

        if (change)
            notifyDataSetChanged();
    }

    @Override
    public void onBindViewHolder(@NonNull EntryViewHolder entryViewHolder, int i) {
        Entry entry = displayedEntries.get(i);

        if (!entry.isTimeBased())
            entry.updateOTP(false);

        if(settings.isHighlightTokenOptionEnabled())
            entryViewHolder.updateColor(entry.getColor());

        entryViewHolder.updateValues(entry);

        entryViewHolder.setLabelSize(settings.getLabelSize());
        entryViewHolder.setLabelScroll(settings.getLabelDisplay(), settings.getCardLayout());

        if(settings.getThumbnailVisible())
            entryViewHolder.setThumbnailSize(settings.getThumbnailSize());
    }

    @Override @NonNull
    public EntryViewHolder onCreateViewHolder(@NonNull ViewGroup viewGroup, int i) {
        int cardLayout = R.layout.component_card_default;

        Constants.CardLayouts layout = settings.getCardLayout();

        if (layout == Constants.CardLayouts.COMPACT) {
            cardLayout = R.layout.component_card_compact;
        } else if (layout == Constants.CardLayouts.FULL) {
            cardLayout = R.layout.component_card_full;
        }

        View itemView = LayoutInflater.from(viewGroup.getContext()).inflate(cardLayout, viewGroup, false);

        EntryViewHolder viewHolder = new EntryViewHolder(context, itemView, settings, thumbnailCache);
        viewHolder.setCallback(new EntryViewHolder.Callback() {
            @Override
            public void onMoveEventStart() {
                if (callback != null)
                    callback.onMoveEventStart();
            }

            @Override
            public void onMoveEventStop() {
                saveChangedOrder();

                if (callback != null)
                    callback.onMoveEventStop();
            }

            @Override
            public void onMenuButtonClicked(View parentView, int position) {
                showPopupMenu(parentView, position);
            }

            @Override
            public void onCopyButtonClicked(String text, int position) {
                copyHandler(position, text, settings.isMinimizeAppOnCopyEnabled());
            }

            @Override
            public void onCardSingleClicked(final int position, final String text) {
                switch (settings.getTapSingle()) {
                    case REVEAL:
                        establishPinIfNeeded(position);
                        cardTapToRevealHandler(position);
                        break;
                    case COPY:
                        establishPinIfNeeded(position);
                        copyHandler(position, text, false);
                        break;
                    case COPY_BACKGROUND:
                        establishPinIfNeeded(position);
                        copyHandler(position, text, true);
                        break;
                    case SEND_KEYSTROKES:
                        establishPinIfNeeded(position);
                        sendKeystrokes(position);
                        break;
                    default:
                        // If tap-to-reveal is disabled a single tab still needs to establish the PIN
                        if (!settings.getTapToReveal())
                            establishPinIfNeeded(position);
                        break;
                }
            }

            @Override
            public void onCardDoubleClicked(final int position, final String text) {
                switch (settings.getTapDouble()) {
                    case REVEAL:
                        establishPinIfNeeded(position);
                        cardTapToRevealHandler(position);
                        break;
                    case COPY:
                        establishPinIfNeeded(position);
                        copyHandler(position, text, false);
                        break;
                    case COPY_BACKGROUND:
                        establishPinIfNeeded(position);
                        copyHandler(position, text, true);
                        break;
                    case SEND_KEYSTROKES:
                        establishPinIfNeeded(position);
                        sendKeystrokes(position);
                        break;
                    default:
                        break;
                }
            }

            @Override
            public void onCounterClicked(int position) {
                increaseCounter(displayedEntries.get(position));
            }

            @Override
            public void onCounterLongPressed(int position) {
                setCounter(position);
            }
        });

        return viewHolder;
    }

    private void establishPinIfNeeded(int position) {
        final Entry entry = displayedEntries.get(position);

        if (entry.getType() == Entry.OTPType.MOTP && entry.getPin().isEmpty())
            establishPIN(position);
    }

    private void copyHandler(final int position, final String text, final boolean dropToBackground) {
        Tools.copyToClipboard(context, text);
        updateLastUsedAndFrequency(displayedEntries.get(position));
        if (dropToBackground) {
            ((MainActivity)context).moveTaskToBack(true);
        }
    }

    private void cardTapToRevealHandler(final int position) {
        final Entry entry = displayedEntries.get(position);
        final long listId = entry.getListId();

        if (entry.isVisible()) {
            hideEntry(listId);
        } else {
            cancelHideTask(entry);
            entry.setHideTask(() -> hideEntry(listId));
            taskHandler.postDelayed(entry.getHideTask(), settings.getTapToRevealTimeout() * 1000L);

            if (entry.isCounterBased())
                increaseCounter(entry);

            entry.setVisible(true);
            notifyEntryChanged(entry);
        }
    }

    private void increaseCounter(Entry entry) {
        entry.setCounter(entry.getCounter() + 1);
        entry.updateOTP(false);
        notifyEntryChanged(entry);

        saveEntries(settings.getAutoBackupEncryptedFullEnabled());
    }

    private void cancelHideTask(Entry entry) {
        if (entry.getHideTask() != null)
            taskHandler.removeCallbacks(entry.getHideTask());

        entry.setHideTask(null);
    }

    private void hideEntry(long listId) {
        Entry entry = getEntryById(listId);

        // Deleted (or replaced by a restored backup) while it was revealed
        if (entry == null)
            return;

        cancelHideTask(entry);
        entry.setVisible(false);

        if (updateLastUsedAndFrequency(entry))
            notifyEntryChanged(entry);
    }

    private void setCounter(final int pos) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        int marginSmall = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_small);
        int marginMedium = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_medium);

        final EditText input = new EditText(context);
        input.setLayoutParams(new  FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final long listId = displayedEntries.get(pos).getListId();
        input.setText(String.format(Locale.ENGLISH, "%d", displayedEntries.get(pos).getCounter()));
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setSingleLine();

        FrameLayout container = new FrameLayout(context);
        container.setPaddingRelative(marginMedium, marginSmall, marginMedium, 0);
        container.addView(input);

        AlertDialog dialog = builder.setTitle(R.string.dialog_title_counter)
                .setView(container)
                .setPositiveButton(R.string.button_save, (dialogInterface, i) -> {
                    Entry e = getEntryById(listId);
                    if (e == null)
                        return;

                    e.setCounter(Long.parseLong(input.getEditableText().toString()));
                    notifyEntryChanged(e);

                    saveEntries(settings.getAutoBackupEncryptedFullEnabled());
                })
                .setNegativeButton(android.R.string.cancel, (dialogInterface, i) -> {})
                .create();
        addCounterValidationWatcher(input, dialog);
        dialog.show();
    }

    private void addCounterValidationWatcher(EditText input, AlertDialog dialog) {
        TextWatcher counterWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            }

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {
            }

            @Override
            public void afterTextChanged(Editable input) {
                Button positive = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
                if (positive != null) {
                    positive.setEnabled(isZeroOrPositiveLongInput(input));
                }
            }

            private boolean isZeroOrPositiveLongInput(Editable input) {
                try {
                    return !TextUtils.isEmpty(input) && (Long.parseLong(input.toString()) >= 0);
                } catch (NumberFormatException e) {
                    return false;
                }
            }
        };
        input.addTextChangedListener(counterWatcher);
    }

    private boolean updateLastUsedAndFrequency(Entry entry) {
        entry.setLastUsed(System.currentTimeMillis());
        entry.setUsedFrequency(entry.getUsedFrequency() + 1);
        saveEntries(false);

        if (sortMode == SortMode.LAST_USED) {
            displayedEntries = EntryList.sortEntries(displayedEntries, sortMode);
            notifyDataSetChanged();
            return false;
        } else if (sortMode == SortMode.MOST_USED) {
            displayedEntries = EntryList.sortEntries(displayedEntries, sortMode);
            notifyDataSetChanged();
            return false;
        }

        return true;
    }

    @Override
    public boolean onItemMove(int fromPosition, int toPosition) {
        if (sortMode == SortMode.UNSORTED && entries.isEqual(displayedEntries)) {
            entries.swapEntries(fromPosition, toPosition);

            displayedEntries = entries.getEntries();
            notifyItemMoved(fromPosition, toPosition);

            orderChanged = true;
        }

        return true;
    }

    public void changeThumbnail(final int pos) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        int marginSmall = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_small);
        int marginMedium = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_medium);

        final Entry entry = displayedEntries.get(pos);
        final long listId = entry.getListId();
        final ThumbnailSelectionAdapter thumbnailAdapter = new ThumbnailSelectionAdapter(context, entry.getIssuer(), entry.getLabel());

        final EditText input = new EditText(context);
        input.setLayoutParams(new  FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        input.setSingleLine();

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {}

            @Override
            public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {}

            @Override
            public void afterTextChanged(Editable editable) {
                thumbnailAdapter.filter(editable.toString());
            }
        });

        int gridPadding = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_small);
        int gridBackground = Tools.getThemeColor(context, R.attr.thumbnailBackground);

        GridView grid = new GridView(context);
        grid.setAdapter(thumbnailAdapter);
        grid.setBackgroundColor(gridBackground);
        grid.setPadding(gridPadding, gridPadding, gridPadding, gridPadding);
        grid.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int thumbnailSize = settings.getThumbnailSize();
        grid.setColumnWidth(thumbnailSize);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setVerticalSpacing(context.getResources().getDimensionPixelSize(R.dimen.activity_margin_medium));
        grid.setHorizontalSpacing(context.getResources().getDimensionPixelSize(R.dimen.activity_margin_medium));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        layout.addView(input);
        layout.addView(grid);

        FrameLayout container = new FrameLayout(context);
        container.setPaddingRelative(marginMedium, marginSmall, marginMedium, 0);
        container.addView(layout);

        final AlertDialog alert = builder.setTitle(R.string.menu_popup_change_image)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, (dialogInterface, i) -> {})
                .create();

        grid.setOnItemClickListener((parent, view, position, id) -> {
            EntryThumbnail.EntryThumbnails thumbnail = EntryThumbnail.EntryThumbnails.Default;
            try {
                int realPos = thumbnailAdapter.getRealIndex(position);
                thumbnail = EntryThumbnail.EntryThumbnails.values()[realPos];
            } catch (Exception e) {
                e.printStackTrace();
            }

            Entry e = getEntryById(listId);
            if (e != null) {
                e.setThumbnail(thumbnail);

                saveEntries(settings.getAutoBackupEncryptedFullEnabled());
                notifyEntryChanged(e);
            }
            alert.cancel();
        });

        alert.show();
    }

    public void establishPIN(final int pos) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        int marginSmall = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_small);
        int marginMedium = context.getResources().getDimensionPixelSize(R.dimen.activity_margin_medium);

        final EditText input = new EditText(context);
        input.setLayoutParams(new  FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        input.setRawInputType(InputType.TYPE_NUMBER_VARIATION_PASSWORD  | InputType.TYPE_CLASS_NUMBER);
        final long listId = displayedEntries.get(pos).getListId();
        input.setText(displayedEntries.get(pos).getPin());
        input.setSingleLine();
        input.requestFocus();
        input.setTransformationMethod(new PasswordTransformationMethod());
        UIHelper.showKeyboard(context, input, true);

        FrameLayout container = new FrameLayout(context);
        container.setPaddingRelative(marginMedium, marginSmall, marginMedium, 0);
        container.addView(input);

        builder.setTitle(R.string.dialog_title_pin)
                .setCancelable(false)
                .setView(container)
                .setPositiveButton(R.string.button_accept, (dialogInterface, i) -> {
                    Entry e = getEntryById(listId);
                    if (e != null) {
                        e.setPin(input.getEditableText().toString());
                        e.updateOTP(true);
                        notifyEntryChanged(e);
                    }
                    UIHelper.hideKeyboard(context, input);
                })
                .setNegativeButton(android.R.string.cancel, (dialogInterface, i) -> UIHelper.hideKeyboard(context, input))
                .create()
                .show();
    }

    @SuppressLint("StringFormatInvalid")
    public void removeItem(final int pos) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        final long listId = displayedEntries.get(pos).getListId();
        String label = displayedEntries.get(pos).getLabel();
        String message = context.getString(R.string.dialog_msg_confirm_delete, label);

        builder.setTitle(R.string.dialog_title_remove)
                .setMessage(message)
                .setPositiveButton(R.string.yes, (dialogInterface, i) -> {
                    // Not by position: the list may have been re-sorted while this dialog was open
                    Entry e = getEntryById(listId);
                    if (e == null)
                        return;

                    cancelHideTask(e);
                    entries.removeEntry(e);

                    int position = getDisplayPosition(listId);
                    if (position >= 0) {
                        displayedEntries.remove(position);
                        notifyItemRemoved(position);
                    }

                    saveEntries(settings.getAutoBackupEncryptedFullEnabled());
                })
                .setNegativeButton(R.string.no, (dialogInterface, i) -> {})
                .show();
    }

    // sends the current OTP code via a "Send Action" with the MIME type "text/x-keystrokes"
    // other apps (eg. https://github.com/KDE/kdeconnect-android ) can listen for this and handle
    // the current code on their own (eg. sending it to a connected device/browser/...)
    private void sendKeystrokes(final int pos) {
        String otp = displayedEntries.get(pos).getCurrentOTP();
        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/x-keystrokes");
        sendIntent.putExtra(Intent.EXTRA_TEXT, otp);
        if (sendIntent.resolveActivity(this.context.getPackageManager()) != null) {
            this.context.startActivity(sendIntent);
        }
    }

    private void showQRCode(final int pos) {
        Uri uri = displayedEntries.get(pos).toUri();
        if (uri != null) {
            Bitmap bitmap;
            try {
                bitmap = new BarcodeEncoder().encodeBitmap(uri.toString(), BarcodeFormat.QR_CODE, 0, 0);
            } catch(Exception ignored) {
                Toast.makeText(context, R.string.toast_qr_failed_to_generate, Toast.LENGTH_LONG).show();
                return;
            }
            BitmapDrawable drawable = new BitmapDrawable(context.getResources(), bitmap);
            drawable.setFilterBitmap(false);

            ImageView image = new ImageView(context);
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImageDrawable(drawable);

            new AlertDialog.Builder(context)
                    .setTitle(R.string.dialog_title_qr_code)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> {})
                    .setView(image)
                    .create()
                    .show();
        } else {
            Toast.makeText(context, R.string.toast_qr_unsuported, Toast.LENGTH_LONG).show();
        }
    }

    private void showPopupMenu(View view, final int menuPos) {
        final long listId = displayedEntries.get(menuPos).getListId();

        View menuItemView = view.findViewById(R.id.menuButton);
        PopupMenu popup = new PopupMenu(view.getContext(), menuItemView);
        MenuInflater inflate = popup.getMenuInflater();
        inflate.inflate(R.menu.menu_popup, popup.getMenu());

        if (displayedEntries.get(menuPos).getType() == Entry.OTPType.MOTP){
             MenuItem item = popup.getMenu().getItem(ESTABLISH_PIN_MENU_INDEX);
             item.setVisible(true);
        }

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();

            // The entry may have moved since the menu was opened
            int pos = getDisplayPosition(listId);
            if (pos == RecyclerView.NO_POSITION)
                return true;

            if (id == R.id.menu_popup_edit) {
                ManualEntryDialog.show((MainActivity) context, settings, EntriesCardAdapter.this, displayedEntries.get(pos), () -> saveAndRefresh(settings.getAutoBackupEncryptedFullEnabled()));
                return true;
            } else if(id == R.id.menu_popup_changeImage) {
                changeThumbnail(pos);
                return true;
            } else if (id == R.id.menu_popup_establishPin) {
                establishPIN(pos);
                return true;
            } else if (id == R.id.menu_popup_remove) {
                removeItem(pos);
                return true;
            } else if (id == R.id.menu_popup_show_qr_code) {
                showQRCode(pos);
                return true;
            } else if (id == R.id.menu_send_keystrokes) {
                sendKeystrokes(pos);
                return true;
            } else {
                return false;
            }
        });
        popup.show();
    }

    public void setSortMode(SortMode mode) {
        this.sortMode = mode;
        entriesChanged(RecyclerView.NO_POSITION);
    }

    public SortMode getSortMode() {
        return this.sortMode;
    }

    public void setCallback(Callback cb) {
        this.callback = cb;
    }

    public EntryFilter getFilter() {
        if (filter == null)
            filter = new EntryFilter();

        return filter;
    }

    public void clearFilter() {
        if (filter != null)
            filter = null;
    }

    public List<String> getTags() {
        return entries.getAllTags();
    }

    public class EntryFilter extends Filter {
        private final List<Constants.SearchIncludes> filterValues = settings.getSearchValues();

        @Override
        protected FilterResults performFiltering(CharSequence constraint) {
            ArrayList<Entry> filtered = entries.getFilteredEntries(constraint, filterValues, sortMode);

            final FilterResults filterResults = new FilterResults();
            filterResults.count = filtered.size();
            filterResults.values = filtered;

            return filterResults;
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void publishResults(CharSequence constraint, @NonNull FilterResults results) {
            displayedEntries = (ArrayList<Entry>) results.values;
            notifyDataSetChanged();
        }
    }

    public interface Callback {
        void onMoveEventStart();
        void onMoveEventStop();
    }
}
