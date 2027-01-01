package org.local.shield;

import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ManualTest {
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test public void noRequestedPermissionsAndNoServices() throws Exception {
        assertEquals("org.local.shield.manual", app.getPackageName());
        PackageInfo info = app.getPackageManager().getPackageInfo(app.getPackageName(),
                PackageManager.GET_PERMISSIONS | PackageManager.GET_SERVICES);
        assertTrue(info.requestedPermissions == null || info.requestedPermissions.length == 0);
        assertTrue(info.services == null || info.services.length == 0);
    }

    private Intent share(String s) {
        return new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(app.getPackageName())
                .putExtra(Intent.EXTRA_TEXT, s).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    @Test public void shareNeedsConfirmationAndClearsAfterScan() {
        String message = "UPI PIN pampandi";
        Intent incoming = share(message);
        assertNotNull(incoming.resolveActivity(app.getPackageManager()));
        try (ActivityScenario<Home> scenario = ActivityScenario.launch(incoming)) {
            scenario.onActivity(home -> {
                EditText editor = home.findViewById(R.id.message);
                assertEquals(message, editor.getText().toString());
                assertFalse(home.getIntent().hasExtra(Intent.EXTRA_TEXT));
                home.findViewById(R.id.scan).performClick();
                assertEquals("", editor.getText().toString());
            });
            AtomicBoolean complete = new AtomicBoolean();
            long deadline = SystemClock.elapsedRealtime() + 10000;
            while (!complete.get() && SystemClock.elapsedRealtime() < deadline) {
                scenario.onActivity(home -> {
                    TextView result = home.findViewById(R.id.result);
                    if (home.findViewById(R.id.scan).isEnabled()) {
                        assertTrue(result.getText().toString().contains("OTP")
                                || result.getText().toString().contains("caller"));
                        complete.set(true);
                    }
                });
                if (!complete.get()) SystemClock.sleep(100);
            }
            assertTrue("Shared message scanned", complete.get());
            scenario.recreate();
            scenario.onActivity(home -> assertEquals("", ((EditText)home.findViewById(R.id.message)).getText().toString()));
        }
    }

    @Test public void rejectOversizeShare() {
        String sample = new String(new char[4097]).replace('\0', 'a');
        try (ActivityScenario<Home> scenario = ActivityScenario.launch(share(sample))) {
            scenario.onActivity(home -> assertEquals("", ((EditText)home.findViewById(R.id.message)).getText().toString()));
        }
    }
}
