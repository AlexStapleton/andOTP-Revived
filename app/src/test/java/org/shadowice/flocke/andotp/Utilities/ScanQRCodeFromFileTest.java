package org.shadowice.flocke.andotp.Utilities;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ScanQRCodeFromFileTest {
    @Test
    public void onlyScalesVeryLargeImages() {
        assertEquals(1, ScanQRCodeFromFile.sampleSize(1080, 2400));   // screenshot
        assertEquals(1, ScanQRCodeFromFile.sampleSize(4032, 3024));   // 12 MP photo
        assertEquals(2, ScanQRCodeFromFile.sampleSize(8160, 6120));   // 50 MP photo
        assertEquals(4, ScanQRCodeFromFile.sampleSize(16320, 12240)); // 200 MP photo
    }
}
