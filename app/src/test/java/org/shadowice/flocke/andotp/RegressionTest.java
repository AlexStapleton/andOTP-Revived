package org.shadowice.flocke.andotp;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.view.View;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowBitmapFactory;
import org.robolectric.shadows.ShadowEnvironment;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;
import org.shadowice.flocke.andotp.Activities.AuthenticateActivity;
import org.shadowice.flocke.andotp.Activities.BackupActivity;
import org.shadowice.flocke.andotp.Activities.MainActivity;
import org.shadowice.flocke.andotp.Activities.SettingsActivity;
import org.shadowice.flocke.andotp.Database.Entry;
import org.shadowice.flocke.andotp.Tasks.ChangeCredentialsTask;
import org.shadowice.flocke.andotp.Utilities.BackgroundLock;
import org.shadowice.flocke.andotp.Utilities.Constants;
import org.shadowice.flocke.andotp.Utilities.DatabaseHelper;
import org.shadowice.flocke.andotp.Utilities.EncryptionHelper;
import org.shadowice.flocke.andotp.Utilities.KeyStoreHelper;
import org.shadowice.flocke.andotp.Utilities.ScanQRCodeFromFile;
import org.shadowice.flocke.andotp.Utilities.Settings;
import org.shadowice.flocke.andotp.Utilities.TokenCalculator;
import org.shadowice.flocke.andotp.Utilities.UnlockedSession;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.crypto.SecretKey;

/** Regression tests for bugs in the screens of the app, run on the Android framework of Robolectric. */
@RunWith(AndroidJUnit4.class)
@Config(sdk = 35)
public class RegressionTest {
    private static final int REVEAL_SECONDS = 5;

    private final Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        FakeAndroidKeyStore.install();
        KeyStoreHelper.wipeKeys(context);

        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear()
                .putBoolean("pref_security_backup_warning_shown", true)
                // Its animation restarts every second, so the simulated main thread would never be idle
                .putBoolean(context.getString(R.string.settings_key_hide_global_timeout), true)
                .putBoolean("pref_dialog_hide_auto_time", true)
                .putBoolean("pref_last_used_dialog_shown", true)
                .commit();
        PreferenceManager.setDefaultValues(context, R.xml.preferences, true);
        DatabaseHelper.wipeDatabase(context);
        UnlockedSession.lock();
    }

    @After
    public void tearDown() {
        prefs.edit().clear().commit();
        DatabaseHelper.wipeDatabase(context);
    }

    private SecretKey keyStoreKey() {
        return KeyStoreHelper.loadEncryptionKeyFromKeyStore(context, true);
    }

    private void saveEntries(SecretKey key, String... labels) {
        ArrayList<Entry> entries = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            Entry entry = new Entry(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", 30, 6, "", labels[i],
                    TokenCalculator.DEFAULT_ALGORITHM, new ArrayList<>());
            entry.setLastUsed(1000 - i); // Same order when sorted by last used
            entries.add(entry);
        }
        assertTrue(DatabaseHelper.saveDatabase(context, entries, key));
    }

    private List<String> savedLabels(SecretKey key) {
        List<String> labels = new ArrayList<>();
        for (Entry entry : DatabaseHelper.loadDatabase(context, key))
            labels.add(entry.getLabel());
        Collections.sort(labels);
        return labels;
    }

    private static Matcher<View> inCardOf(int id, String label) {
        return allOf(withId(id), isDescendantOfA(allOf(withId(R.id.card_view), hasDescendant(withText(label)))));
    }

    private void revealByTapFor(int seconds) {
        prefs.edit().putString("pref_tap_single", "reveal").putInt("pref_tap_to_reveal_timeout", seconds).commit();
    }

    private static void reveal(String label) {
        onView(inCardOf(R.id.coverLayout, label)).perform(click());
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS); // Single taps are only handled after the double tap timeout
        onView(inCardOf(R.id.valueText, label)).check(matches(isDisplayed()));
    }

    @Test
    public void deletesTheConfirmedEntryEvenIfTheListIsResorted() {
        prefs.edit().putString("pref_sort_mode", "LAST_USED").commit();
        revealByTapFor(REVEAL_SECONDS);
        saveEntries(keyStoreKey(), "alice", "bob", "carol");

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            reveal("carol");
            onView(inCardOf(R.id.menuButton, "bob")).perform(click());
            onView(withText(R.string.menu_popup_remove)).perform(click());

            // carol is hidden again and moves to the top, so bob is now where carol was
            ShadowLooper.idleMainLooper(REVEAL_SECONDS + 1, TimeUnit.SECONDS);
            onView(withText(R.string.yes)).inRoot(isDialog()).perform(click());
        }

        List<String> expected = new ArrayList<>();
        Collections.addAll(expected, "alice", "carol");
        assertEquals(expected, savedLabels(keyStoreKey()));
    }

    @Test
    public void deletingARevealedEntryDoesNotCrash() {
        revealByTapFor(REVEAL_SECONDS);
        saveEntries(keyStoreKey(), "alice", "bob");

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            reveal("bob");
            onView(inCardOf(R.id.menuButton, "bob")).perform(click());
            onView(withText(R.string.menu_popup_remove)).perform(click());
            onView(withText(R.string.yes)).inRoot(isDialog()).perform(click());

            ShadowLooper.idleMainLooper(REVEAL_SECONDS + 1, TimeUnit.SECONDS);
            assertEquals(Lifecycle.State.RESUMED, scenario.getState());
        }

        assertEquals(Collections.singletonList("alice"), savedLabels(keyStoreKey()));
    }

    @Test
    public void editsAreSaved() {
        saveEntries(keyStoreKey(), "alice");

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(inCardOf(R.id.menuButton, "alice")).perform(click());
            onView(withText(R.string.menu_popup_edit)).perform(click());
            onView(withId(R.id.manual_label)).inRoot(isDialog()).perform(replaceText("renamed"), closeSoftKeyboard());
            onView(withText(R.string.button_save)).inRoot(isDialog()).perform(click());
        }

        assertEquals(Collections.singletonList("renamed"), savedLabels(keyStoreKey()));
    }

    @Test
    public void editsSurviveLeavingAndReturningToTheApp() {
        saveEntries(keyStoreKey(), "alice");

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            onView(inCardOf(R.id.menuButton, "alice")).perform(click());
            onView(withText(R.string.menu_popup_edit)).perform(click());

            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.moveToState(Lifecycle.State.RESUMED);

            onView(withId(R.id.manual_label)).inRoot(isDialog()).perform(replaceText("renamed"), closeSoftKeyboard());
            onView(withText(R.string.button_save)).inRoot(isDialog()).perform(click());
        }

        assertEquals(Collections.singletonList("renamed"), savedLabels(keyStoreKey()));
    }

    private ChangeCredentialsTask.Result changePassword(SecretKey databaseKey, String password) throws Exception {
        ChangeCredentialsTask task = new ChangeCredentialsTask(context, Constants.EncryptionType.PASSWORD,
                databaseKey, Constants.AuthMethod.PASSWORD, password);
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<ChangeCredentialsTask.Result> result = new AtomicReference<>();
        task.setCallback(r -> {
            result.set(r);
            done.countDown();
        });
        task.execute();
        for (int i = 0; i < 600 && done.getCount() > 0; i++) {
            done.await(100, TimeUnit.MILLISECONDS);
            Shadows.shadowOf(Looper.getMainLooper()).idle(); // Delivers the result
        }
        assertEquals(0, done.getCount());
        return result.get();
    }

    @Test
    public void failedPasswordChangeKeepsTheOldPassword() throws Exception {
        Settings settings = new Settings(context);
        settings.setEncryption(Constants.EncryptionType.PASSWORD);
        settings.setAuthMethod(Constants.AuthMethod.PASSWORD);
        SecretKey key = EncryptionHelper.generateSymmetricKey(settings.setAuthCredentials("old password"));
        saveEntries(key, "alice");
        String oldHash = settings.getAuthCredentials();
        int oldIterations = settings.getIterations();

        // The database can't be re-encrypted, because the key is wrong
        SecretKey wrongKey = EncryptionHelper.generateSymmetricKey(new byte[16]);
        assertFalse(changePassword(wrongKey, "new password").success);

        assertEquals(oldHash, settings.getAuthCredentials());
        assertEquals(oldIterations, settings.getIterations());
        assertEquals(Collections.singletonList("alice"), savedLabels(key));

        // With the right key it works, and the new password opens the database
        assertTrue(changePassword(key, "new password").success);
        byte[] newKey = EncryptionHelper.generatePBKDF2Credentials("new password", settings.getSalt(), settings.getIterations()).key;
        assertEquals(Collections.singletonList("alice"), savedLabels(EncryptionHelper.generateSymmetricKey(newKey)));
    }

    @Test
    public void unreadableQrImageIsReportedInsteadOfCrashing() throws Exception {
        File svg = new File(context.getCacheDir(), "code.svg");
        try (FileOutputStream out = new FileOutputStream(svg)) {
            out.write("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8));
        }

        // Like on a device: files that are not an image can't be decoded
        ShadowEnvironment.setExternalStorageState(Environment.MEDIA_MOUNTED);
        ShadowBitmapFactory.setAllowInvalidImageData(false);
        assertNull(ScanQRCodeFromFile.scanQRImage(context, Uri.fromFile(svg)));
        assertEquals(context.getString(R.string.toast_file_load_error), ShadowToast.getTextOfLatestToast());
    }

    /** What Android reports to the app-wide observer shortly after the last screen was closed. */
    private void sendAppToBackground() {
        BackgroundLock lock = ReflectionHelpers.callConstructor(BackgroundLock.class,
                ReflectionHelpers.ClassParameter.from(Context.class, context));
        lock.onStop(ProcessLifecycleOwner.get());
    }

    @Test
    public void backgroundOnlyLocksTheSessionIfEnabled() {
        UnlockedSession.unlock(keyStoreKey());

        prefs.edit().putString("pref_auth", "pin").putBoolean("pref_relock_background", false).commit();
        sendAppToBackground();
        assertTrue(UnlockedSession.isUnlocked());

        prefs.edit().putString("pref_auth", "none").putBoolean("pref_relock_background", true).commit();
        sendAppToBackground();
        assertTrue(UnlockedSession.isUnlocked());

        prefs.edit().putString("pref_auth", "pin").commit();
        sendAppToBackground();
        assertFalse(UnlockedSession.isUnlocked());
    }

    /** Opens the screen, then leaves and reopens the app with "relock on background" enabled. */
    private <A extends Activity> ActivityScenario<A> leaveAndReturn(Class<A> screen) {
        prefs.edit().putString("pref_auth", "pin").putBoolean("pref_relock_background", true).commit();
        UnlockedSession.unlock(keyStoreKey());

        Shadows.shadowOf((Application) context).clearNextStartedActivities();
        ActivityScenario<A> scenario = ActivityScenario.launch(screen);
        scenario.onActivity(activity -> assertNull(Shadows.shadowOf(activity).getNextStartedActivity()));

        scenario.moveToState(Lifecycle.State.CREATED);
        sendAppToBackground();
        assertFalse(UnlockedSession.isUnlocked());

        scenario.moveToState(Lifecycle.State.RESUMED);
        return scenario;
    }

    private <A extends Activity> void checkAsksForThePinAgain(Class<A> screen) {
        for (int result : new int[] { Activity.RESULT_CANCELED, Activity.RESULT_OK }) {
            try (ActivityScenario<A> scenario = leaveAndReturn(screen)) {
                scenario.onActivity(activity -> {
                    ShadowActivity shadow = Shadows.shadowOf(activity);
                    ShadowActivity.IntentForResult auth = shadow.getNextStartedActivityForResult();
                    assertEquals(AuthenticateActivity.class.getName(), auth.intent.getComponent().getClassName());

                    shadow.receiveResult(auth.intent, result, new Intent());
                    assertEquals(result != Activity.RESULT_OK, activity.isFinishing());
                    assertEquals(result == Activity.RESULT_OK, UnlockedSession.isUnlocked());
                });
            }
        }
    }

    @Test
    public void backupAsksForThePinAfterLeavingTheApp() {
        checkAsksForThePinAgain(BackupActivity.class);
    }

    @Test
    public void settingsAskForThePinAfterLeavingTheApp() {
        checkAsksForThePinAgain(SettingsActivity.class);
    }
}
