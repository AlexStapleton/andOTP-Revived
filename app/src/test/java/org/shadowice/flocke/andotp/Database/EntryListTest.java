package org.shadowice.flocke.andotp.Database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.shadowice.flocke.andotp.Utilities.Constants;

import java.util.ArrayList;

/** Dialogs and timers identify an entry by its list ID, which has to survive sorting and reloading. */
public class EntryListTest {
    private final EntryList list = new EntryList();

    private static Entry entry(String label) throws Exception {
        JSONObject json = new JSONObject();
        json.put("secret", "JBSWY3DPEHPK3PXP");
        json.put("issuer", "Example");
        json.put("label", label);
        json.put("type", "TOTP");
        return new Entry(json);
    }

    @Before
    public void fillList() throws Exception {
        list.addEntry(entry("alice"));
        list.addEntry(entry("bob"));
        list.addEntry(entry("carol"));
    }

    @Test
    public void idStillFindsTheEntryAfterResorting() {
        ArrayList<Entry> before = list.getEntriesSorted(Constants.SortMode.LAST_USED);
        Entry bob = before.get(1);

        // Another entry was used while the delete dialog for "bob" is open
        before.get(2).setLastUsed(1000);
        ArrayList<Entry> after = list.getEntriesSorted(Constants.SortMode.LAST_USED);

        assertNotSame(bob, after.get(1));
        assertSame(bob, list.getEntryById(bob.getListId()));

        list.removeEntry(list.getEntryById(bob.getListId()));
        assertEquals(2, list.getEntries().size());
        assertEquals("alice", list.getEntry(0).getLabel());
        assertEquals("carol", list.getEntry(1).getLabel());
        assertNull(list.getEntryById(bob.getListId()));
    }

    @Test
    public void idFindsTheCurrentObjectAfterReloading() throws Exception {
        Entry oldBob = list.getEntry(1);
        Runnable hideTask = () -> {};
        oldBob.setHideTask(hideTask);

        ArrayList<Entry> reloaded = new ArrayList<>();
        reloaded.add(entry("alice"));
        reloaded.add(entry("bob"));
        reloaded.add(entry("carol"));
        list.updateEntries(reloaded, true);

        Entry newBob = list.getEntryById(oldBob.getListId());
        assertNotSame(oldBob, newBob);
        assertSame(reloaded.get(1), newBob);
        assertSame(list.getEntry(1), newBob);
        assertSame(hideTask, newBob.getHideTask());
    }

    @Test
    public void removesTheRightOneOfTwoEqualEntries() throws Exception {
        // Editing can make two entries equal
        Entry bob = list.getEntry(1);
        bob.setLabel("alice");

        list.removeEntry(bob);

        assertEquals(2, list.getEntries().size());
        assertEquals(1, list.getEntry(0).getListId());
        assertEquals("carol", list.getEntry(1).getLabel());
    }
}
