package org.local.shield;

import android.app.*;
import android.content.*;

/** Only fixed, localized strings cross the boundary into Android notification history. */
final class Alerts {
    static final int RISK = 1, FAILURE = 2, TEST = 3;

    static void setup(Context c, Prefs prefs) {
        c.getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(Prefs.CHANNEL, prefs.t("Risk alerts", "ప్రమాద హెచ్చరికలు"),
                        NotificationManager.IMPORTANCE_HIGH));
    }

    static boolean enabled(NotificationManager manager) {
        NotificationChannel ch = manager.getNotificationChannel(Prefs.CHANNEL);
        return manager.areNotificationsEnabled() && (ch == null || ch.getImportance() != 0);
    }

    static boolean post(Context c, Prefs p, int type) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        setup(c, p);
        if (!enabled(manager)) return false;
        String title;
        String body;
        switch (type) {
            case TEST:
                title = p.t("Protect Shield test", "ప్రొటెక్ట్ షీల్డ్ పరీక్ష");
                body = p.t("Sample check passed. This is a test alert.",
                        "నమూనా పరీక్ష పూర్తయింది. ఇది పరీక్ష కోసం పంపిన హెచ్చరిక.");
                break;
            case FAILURE:
                title = p.t("Scan unavailable", "స్కాన్ కాలేదు");
                body = p.t("The message was not checked. Verify the sender independently.",
                        "మెసేజ్ తనిఖీ కాలేదు. పంపినవారిని వేరే మార్గంలో నిర్ధారించండి.");
                break;
            case RISK:
                title = p.t("Possible scam", "మోసం కావచ్చు");
                body = p.t("Check the sender independently. Keep codes private.",
                        "పంపినవారిని వేరే మార్గంలో నిర్ధారించండి. కోడ్‌లు చెప్పకండి.");
                break;
            default: throw new IllegalArgumentException("Unexpected alert type");
        }
        try {
            PendingIntent home = PendingIntent.getActivity(c, 0,
                    new Intent(c, Home.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification.Builder b = new Notification.Builder(c, Prefs.CHANNEL)
                    .setSmallIcon(R.drawable.ic_shield).setVisibility(Notification.VISIBILITY_SECRET)
                    .setContentTitle(title).setContentText(body).setContentIntent(home)
                    .setStyle(new Notification.BigTextStyle().bigText(body)).setAutoCancel(true);
            if (type == TEST) b.setTimeoutAfter(60000);
            manager.notify(type, b.build());
            return true;
        } catch (SecurityException denied) {
            return false;
        }
    }
}
