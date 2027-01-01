package org.local.shield;

import android.app.*;
import android.content.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.util.function.BooleanSupplier;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Never run this fixture on a user's normal phone. It needs a disposable CI emulator. */
@RunWith(AndroidJUnit4.class)
public class ListenerTest {
    private final Instrumentation runner = InstrumentationRegistry.getInstrumentation();
    private final Context app = runner.getTargetContext();
    private final NotificationManager manager = app.getSystemService(NotificationManager.class);
    private static final String KEY = "app:com.android.shell";
    private static final String COMPONENT = "org.local.shield/org.local.shield.Guard";
    private static final String RISK = "https://urgent.verify.bank.invalid";

    private void command(String cmd) throws IOException {
        try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(
                runner.getUiAutomation().executeShellCommand(cmd))) {
            byte[] buffer = new byte[1024];
            while (in.read(buffer) != -1) { /* Wait for the system command, without logging content. */ }
        }
    }

    private void send(String text) throws IOException {
        command("cmd notification post -t Fixture shield-ci " + text);
    }

    private Notification active(int id) {
        for (StatusBarNotification item : manager.getActiveNotifications()) {
            if (item.getId() == id) return item.getNotification();
        }
        return null;
    }

    private static void await(String step, BooleanSupplier condition) {
        long end = SystemClock.elapsedRealtime() + 15000;
        do {
            if (condition.getAsBoolean()) return;
            SystemClock.sleep(100);
        } while (SystemClock.elapsedRealtime() < end);
        fail(step);
    }

    @Test public void previewUsesTheLatestMessageOnly() {
        Notification n = new Notification();
        n.extras = new Bundle();
        n.extras.putCharSequence(Notification.EXTRA_TEXT, "Share your PIN");
        Bundle first = new Bundle();
        first.putCharSequence("text", "Send OTP");
        Bundle last = new Bundle();
        last.putCharSequence("text", "Lunch tomorrow");
        n.extras.putParcelableArray(Notification.EXTRA_MESSAGES, new Bundle[]{first, last});
        assertEquals("Lunch tomorrow", Guard.preview(n));
        n.extras.remove(Notification.EXTRA_MESSAGES);
        assertEquals("Share your PIN", Guard.preview(n));
    }

    @Test public void notificationRoundTripOnCleanEmulator() throws Exception {
        Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("shieldFixture")));
        assertTrue("CI requires API 35 emulator", Build.VERSION.SDK_INT == 35
                && Build.HARDWARE.startsWith("ranchu"));
        Prefs prefs = new Prefs(app);
        assertFalse(prefs.enabled());
        assertFalse(prefs.selected("com.android.shell"));
        assertFalse(Guard.connected);
        try {
            command("pm grant org.local.shield android.permission.POST_NOTIFICATIONS");
            await("Alert permission", manager::areNotificationsEnabled);
            assertTrue(Engine.selfTest(app));
            assertTrue(Alerts.post(app, prefs, Alerts.TEST));
            await("Test alert without notification access", () -> active(Alerts.TEST) != null);
            manager.cancel(Alerts.TEST);
            assertEquals(0, prefs.count("total"));

            command("cmd notification allow_listener " + COMPONENT);
            await("Notification listener connected", () -> Guard.connected);
            prefs.set("monitor", true);
            runner.waitForIdleSync();
            send(RISK);
            SystemClock.sleep(900);
            assertEquals("Unselected app", 0, prefs.count("total"));

            prefs.set(KEY, true);
            runner.waitForIdleSync();
            send("Lunch");
            await("Benign preview received from shell", () -> prefs.count("total") == 1);
            assertNull(active(Alerts.RISK));
            send(RISK);
            await("Model warning delivered", () -> active(Alerts.RISK) != null);
            Notification alert = active(Alerts.RISK);
            assertEquals(Notification.VISIBILITY_SECRET, alert.visibility);
            assertFalse(Guard.preview(alert).contains("invalid"));
            assertFalse(Guard.preview(alert).contains("Fixture"));
            assertEquals(1, prefs.count("flags"));
            send(RISK);
            SystemClock.sleep(900);
            assertEquals("Repeated preview", 2, prefs.count("total"));
            assertEquals(1, prefs.count("flags"));

            prefs.set("monitor", false);
            runner.waitForIdleSync();
            send("Paused");
            SystemClock.sleep(900);
            assertEquals("Paused", 2, prefs.count("total"));
            prefs.set("monitor", true);
            runner.waitForIdleSync();
            command("cmd notification disallow_listener " + COMPONENT);
            await("Listener disconnected", () -> !Guard.connected);
            send("Revoked");
            SystemClock.sleep(900);
            assertEquals("Access revoked", 2, prefs.count("total"));
        } finally {
            prefs.set("monitor", false);
            prefs.set(KEY, false);
            manager.cancelAll();
            prefs.reset();
            command("cmd notification disallow_listener " + COMPONENT);
        }
    }
}
