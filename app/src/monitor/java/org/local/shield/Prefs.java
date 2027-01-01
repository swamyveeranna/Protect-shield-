package org.local.shield;

import android.content.*;
import java.util.*;

final class Prefs {
    static final String[] PACKAGES = {
        "com.google.android.apps.messaging", "com.samsung.android.messaging",
        "com.android.mms", "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger"
    };
    static final String[] LABELS = {
        "Google Messages", "Samsung Messages", "Android SMS", "WhatsApp", "WhatsApp Business", "Telegram"
    };
    static final String CHANNEL = "risk";
    private final SharedPreferences store;
    // Only the current app process can use this consent revision.
    static final Object LOCK = new Object();
    static volatile long revision;

    Prefs(Context c) {
        store = c.getSharedPreferences("counts", Context.MODE_PRIVATE);
    }

    boolean enabled() { return store.getBoolean("monitor", false); }
    boolean selected(String pkg) { return store.getBoolean("app:" + pkg, false); }
    boolean allows(String pkg) { return enabled() && selected(pkg); }
    boolean telugu() { return store.getBoolean("te", Locale.getDefault().getLanguage().equals("te")); }
    boolean dark() { return store.getBoolean("dark", false); }
    String t(String en, String te) { return telugu() ? te : en; }
    long count(String key) { return store.getLong(key, 0); }
    int sources() {
        int n = 0;
        for (String pkg : PACKAGES) if (selected(pkg)) n++;
        return n;
    }
    void set(String key, boolean value) {
        synchronized (LOCK) {
            if (key.equals("monitor") || key.startsWith("app:")) revision++;
            store.edit().putBoolean(key, value).apply();
        }
    }
    void increment(String... keys) {
        synchronized (LOCK) {
            SharedPreferences.Editor e = store.edit();
            for (String key : keys) e.putLong(key, count(key) + 1);
            e.apply();
        }
    }
    void reset() {
        synchronized (LOCK) {
            revision++;
            store.edit().remove("total").remove("flags").remove("dropped").remove("failures").apply();
        }
    }
}
