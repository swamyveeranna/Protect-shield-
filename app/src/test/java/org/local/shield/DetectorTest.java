package org.local.shield;

import org.junit.*;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class DetectorTest {
    private Detector detector;

    @Before public void setUp() throws IOException {
        detector = new Detector(Files.newInputStream(Paths.get("src/main/assets/features.tsv")));
    }

    @Test public void featureOrderMatchesTraining() throws Exception {
        List<String> rows = Files.readAllLines(Paths.get("../ml/parity.tsv"));
        assertTrue(rows.size() >= 30);
        for (String row : rows) {
            String[] fields = row.split("\t", 2);
            StringBuilder actual = new StringBuilder();
            for (float f : detector.features(fields[1])) actual.append((int) f);
            assertEquals(fields[1], fields[0], actual.toString());
        }
    }

    @Test public void urgentRequestsDoNotNeedAnMlThreshold() throws Exception {
        for (String raw : new String[]{"Share your OTP", "నీ ఓటీపీ పంపు", "UPI PIN pampandi",
                "మీ ఓటీపీ వెంటనే చెప్పండి", "Never share OTP. But send your PIN",
                "P\u200bin pampandi", "Ｓｅｎｄ ＯＴＰ"}) {
            assertEquals(raw, Detector.Reason.SECRET, detector.assess(raw, x -> 0).reason);
        }
    }

    @Test public void warningsAreNotRequests() throws Exception {
        for (String raw : new String[]{"Never share your OTP", "OTP evariki cheppakandi",
                "మీ ఓటీపీ ఎవరికీ చెప్పకండి", "Do not scan a QR code to receive money",
                "Do not install this app https://test.invalid", "OTP ఎవరికీ పంపొద్దు"}) {
            assertFalse(raw, detector.assess(raw, x -> .25f).alert);
        }
    }

    @Test public void localUrlAndPaymentChecks() throws Exception {
        for (String url : new String[]{"https://bank.invalid@evil.invalid/login",
                "http://192.0.2.1", "https://xn--abc.invalid"}) {
            assertEquals(Detector.Reason.URL, detector.assess(url, x -> 0).reason);
        }
        assertEquals(Detector.Reason.LINK_ONLY, detector.assess("https://test.invalid", x -> 0).reason);
        assertEquals(Detector.Reason.PAYMENT, detector.assess("upi://pay?pa=demo@bank", x -> 0).reason);
        assertEquals(Detector.Reason.PAYMENT, detector.assess("Scan QR to receive money", x -> 0).reason);
        assertEquals(Detector.Reason.INSTALL, detector.assess("Install AnyDesk for bank support", x -> 0).reason);
    }

    @Test public void unknownOrOversizedIsNotALowRiskVerdict() throws Exception {
        assertEquals(Detector.Reason.UNCERTAIN, detector.assess("", x -> 1).reason);
        assertEquals(Detector.Reason.UNCERTAIN, detector.assess("Lunch tomorrow", x -> .01f).reason);
        assertEquals(Detector.Reason.UNCERTAIN, detector.assess(new String(new char[4097]).replace('\0','a'), x -> 1).reason);
    }

    @Test public void thresholdIsInclusive() throws Exception {
        assertTrue(detector.assess("bank", x -> .80f).alert);
        assertFalse(detector.assess("bank", x -> .79f).alert);
    }

    @Test(expected = IOException.class) public void invalidScoreIsAnError() throws Exception {
        detector.assess("verify account", x -> Float.NaN);
    }
}
