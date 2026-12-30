package org.local.shield;

import android.content.*;
import android.content.pm.PackageManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.core.app.ActivityScenario;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DeviceTest {
    @Test public void launchAndCheckPermissions() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(PackageManager.PERMISSION_DENIED, ctx.checkSelfPermission(android.Manifest.permission.INTERNET));
        try (ActivityScenario<Home> scenario = ActivityScenario.launch(Home.class)) {
            scenario.onActivity(home -> assertFalse(home.isFinishing()));
        }
    }

    @Test public void bundledModelAndRulesRunOnDevice() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(Detector.Reason.PATTERN,
                Engine.check(ctx,"Urgent verify bank account https://test.invalid").reason);
        assertEquals(Detector.Reason.LOW, Engine.check(ctx,"Never share your OTP").reason);
        assertEquals(Detector.Reason.LOW, Engine.check(ctx,"మీ ఓటీపీ ఎవరికీ చెప్పకండి").reason);
        assertEquals(Detector.Reason.SECRET, Engine.check(ctx,"OTP pampandi").reason);
        assertEquals(Detector.Reason.SECRET, Engine.check(ctx,"నా నంబరుకు ఓటీపీ పంపండి").reason);
    }
}
