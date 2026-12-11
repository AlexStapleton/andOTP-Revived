package org.shadowice.flocke.andotp.Utilities;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;

public class FileHelperTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void overwritesWithShorterDataAndLeavesNoTemporaryFile() throws Exception {
        File file = new File(folder.getRoot(), "secrets.dat");
        byte[] longData = "a much longer first version of the database".getBytes(StandardCharsets.UTF_8);
        byte[] shortData = "short".getBytes(StandardCharsets.UTF_8);

        FileHelper.writeBytesToFile(file, longData);
        assertArrayEquals(longData, FileHelper.readFileToBytes(file));

        FileHelper.writeBytesToFile(file, shortData);
        assertArrayEquals(shortData, FileHelper.readFileToBytes(file));

        assertFalse(new File(folder.getRoot(), "secrets.dat.tmp").exists());
    }
}
