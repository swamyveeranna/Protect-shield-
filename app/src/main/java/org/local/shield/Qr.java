package org.local.shield;

import android.content.ContentResolver;
import android.graphics.*;
import android.net.Uri;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.*;
import java.util.*;

final class Qr {
    // Read one user-picked image with a temporary content grant, never follow its payload.
    static String decode(ContentResolver resolver, Uri uri) throws Exception {
        if (uri == null || !"content".equals(uri.getScheme())) throw new IOException();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        int w = o.outWidth, h = o.outHeight;
        if (w < 1 || h < 1 || w > 16384 || h > 16384) throw new IOException();
        o.inSampleSize = 1;
        while (Math.max(w, h) / o.inSampleSize > 1536) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream in = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, o);
        }
        if (bitmap == null) throw new IOException();
        try {
            return decodeBitmap(bitmap);
        } finally {
            bitmap.recycle();
        }
    }

    static String decodeBitmap(Bitmap bitmap) throws Exception {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        if ((long) w * h > 3000000L) throw new IOException();
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        RGBLuminanceSource src = new RGBLuminanceSource(w, h, pixels);
        BinaryBitmap binary = new BinaryBitmap(new HybridBinarizer(src));
        String value = new QRCodeReader().decode(binary,
                Collections.singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE)).getText();
        if (value == null || value.length() > Detector.LIMIT) throw new IOException();
        return value;
    }
}
