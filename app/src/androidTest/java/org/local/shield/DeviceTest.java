package org.local.shield;

import android.content.*;
import android.app.Notification;
import android.os.Bundle;
import android.graphics.Bitmap;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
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

    @Test public void qrPaymentIsClassifiedLocally() throws Exception {
        String payload = "upi://pay?pa=demo@bank";
        BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 256, 256);
        Bitmap image = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
        try {
            for (int y = 0; y < 256; y++) {
                for (int x = 0; x < 256; x++) {
                    image.setPixel(x, y, matrix.get(x, y) ? 0xff000000 : 0xffffffff);
                }
            }
            String decoded = Qr.decodeBitmap(image);
            assertEquals(payload, decoded);
            Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
            assertEquals(Detector.Reason.PAYMENT, Engine.check(ctx, decoded).reason);
        } finally {
            image.recycle();
        }
    }
}
