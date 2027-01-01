package org.local.shield;

import android.app.*;
import android.content.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;
import java.util.concurrent.*;

public final class Guard extends NotificationListenerService {
    private final ThreadPoolExecutor pool = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(24), new ThreadPoolExecutor.AbortPolicy());
    private final Map<String, Long> recent = new LinkedHashMap<>();
    private Prefs prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener privacy = (p, key) -> {
        if (key != null && (key.startsWith("app:") || key.equals("monitor"))) clearPending();
    };
    private SharedPreferences settings() { return getSharedPreferences("counts", MODE_PRIVATE); }

    @Override public void onCreate() {
        super.onCreate();
        prefs = new Prefs(this);
        settings().registerOnSharedPreferenceChangeListener(privacy);
    }

    @Override public void onListenerConnected() {
        Alerts.setup(this, prefs);
        Engine.connected = true;
    }

    private void clearPending() {
        synchronized (Prefs.LOCK) {
            Prefs.revision++;
            pool.getQueue().clear();
            recent.clear();
        }
    }
    @Override public void onListenerDisconnected() {
        Engine.connected = false;
        clearPending();
    }
    @Override public void onDestroy() {
        settings().unregisterOnSharedPreferenceChangeListener(privacy);
        onListenerDisconnected();
        pool.shutdownNow();
        super.onDestroy();
    }

    static String preview(Notification n) {
        Bundle b = n.extras;
        if (b == null) return "";
        CharSequence body = null;
        Parcelable[] msgs = b.getParcelableArray(Notification.EXTRA_MESSAGES);
        // Do not scan the entire conversation or concatenate unrelated senders.
        if (msgs != null && msgs.length > 0 && msgs[msgs.length - 1] instanceof Bundle) {
            body = ((Bundle) msgs[msgs.length - 1]).getCharSequence("text");
        }
        if (body == null || body.length() == 0) body = b.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (body == null || body.length() == 0) body = b.getCharSequence(Notification.EXTRA_TEXT);
        if (body == null || body.length() == 0) {
            CharSequence[] lines = b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0) body = lines[lines.length - 1];
        }
        if (body == null || body.length() == 0) body = b.getCharSequence(Notification.EXTRA_TITLE);
        if (body == null || body.length() > Detector.LIMIT) return "";
        return body.toString().trim();
    }

    @Override public void onNotificationPosted(StatusBarNotification item) {
        String pkg = item.getPackageName();
        long rev = Prefs.revision;
        if (!Engine.connected || getPackageName().equals(pkg) || !prefs.allows(pkg)) return;
        Notification n = item.getNotification();
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        try {
            String text = preview(n);
            if (text.isEmpty()) {
                prefs.increment("dropped");
                return;
            }
            // Bound duplicate metadata. No raw notification text retained after the job.
            String id = item.getKey().hashCode() + "/" + text.hashCode();
            long now = SystemClock.elapsedRealtime();
            synchronized (Prefs.LOCK) {
                if (rev != Prefs.revision || !Engine.connected) return;
                recent.values().removeIf(time -> now - time > 15000);
                if (recent.containsKey(id)) return;
                if (recent.size() >= 64) recent.remove(recent.keySet().iterator().next());
                pool.execute(() -> scan(pkg, text, rev));
                recent.put(id, now);
            }
        } catch (RuntimeException malformedOrFull) {
            prefs.increment("dropped");
        }
    }

    private void scan(String pkg, String text, long rev) {
        if (rev != Prefs.revision || !Engine.connected || !prefs.allows(pkg)) return;
        Detector.Result result = Engine.check(this, text);
        synchronized (Prefs.LOCK) {
            if (rev != Prefs.revision || !Engine.connected || !prefs.allows(pkg)) return;
            if (result.reason == Detector.Reason.ERROR) prefs.increment("failures");
            else if (result.alert) prefs.increment("total", "flags");
            else prefs.increment("total");
            if (!result.alert && result.reason != Detector.Reason.ERROR) return;
            Alerts.post(this, prefs, result.alert ? Alerts.RISK : Alerts.FAILURE);
        }
    }
}
