package org.local.shield;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.view.View;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

public final class Home extends ScannerActivity {
    private static final int ALERTS = 12;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private NotificationManager nm;
    private TextView status, details, scans, flags, missed;

    @Override void setup() {
        prefs = new Prefs(this);
        nm = getSystemService(NotificationManager.class);
    }
    @Override int initialPage() { return 0; }
    @Override String[] tabLabels() {
        return new String[]{t("Overview","హోమ్"), t("Scan","స్కాన్"), t("Privacy","గోప్యత")};
    }
    @Override void updateSetting(String key, boolean value) { prefs.set(key, value); }
    @Override void renderPage() {
        status = null;
        if (page == 0) overview();
        else if (page == 1) scanner();
        else privacy();
    }

    private void overview() {
        LinearLayout hero = card(0xff12334b);
        label(hero, t("NOTIFICATION MONITOR","నోటిఫికేషన్ పర్యవేక్షణ"), 12, 0xff7fedd1, true);
        status = label(hero, "", 25, Color.WHITE, true);
        details = label(hero, "", 15, 0xffd2e6ef, false);
        gap(hero, 14);
        button(hero, t("Manage access","అనుమతులు మార్చండి"), false, v -> show(2));
        LinearLayout counts = card(surface);
        label(counts, t("Notification events","నోటిఫికేషన్లు"), 18, ink, true);
        gap(counts, 8);
        LinearLayout row = layout(counts, true);
        scans = metric(row, t("Checked","స్కాన్ చేసినవి"));
        flags = metric(row, t("Flagged","హెచ్చరికలు"));
        missed = metric(row, t("Skipped / failed","మినహాయించినవి"));
        gap(counts, 8);
        label(counts, t("Manual checks are excluded. Updates can count again.",
                "మాన్యువల్ స్కాన్లు ఇందులో లేవు. మారిన నోటిఫికేషన్లు మళ్లీ లెక్కలోకి రావచ్చు."), 13, subtle, false);
        button(content, t("Check a message or QR","మెసేజ్ లేదా QR పరీక్షించండి"), true, v -> show(1));
        gap(content, 16);
        label(content, t("On-device demo","ఫోన్‌లోనే పనిచేసే డెమో"), 16, ink, true);
        label(content, t("No Internet permission. Checks visible text only. Missed scams and false alarms are possible. Verify payments directly with your bank.",
                "ఇంటర్నెట్ అనుమతి లేదు. కనిపించే వచనం మాత్రమే తనిఖీ చేస్తుంది. పొరపాట్లు జరగవచ్చు. చెల్లింపులను బ్యాంకుతో నిర్ధారించుకోండి."), 14, subtle, false);
    }
    private TextView metric(LinearLayout parent, String caption) {
        LinearLayout cell = layout(parent, false);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView num = label(cell, "0", 25, accent, true);
        label(cell, caption, 13, subtle, false);
        return num;
    }

    private void privacy() {
        label(content, t("Privacy & controls","గోప్యత, సెట్టింగులు"), 25, ink, true);
        gap(content, 12);
        LinearLayout ui = card(surface);
        toggle(ui, "తెలుగు / Telugu", "te", prefs.telugu(), true);
        toggle(ui, t("Dark mode","డార్క్ మోడ్"), "dark", prefs.dark(), true);
        LinearLayout controls = card(surface);
        label(controls, t("Notification access","నోటిఫికేషన్ అనుమతి"), 18, ink, true);
        label(controls, t("Android grants broad access to private previews. Only apps you select below are scanned when monitoring is on. Revoke access in system settings to disconnect completely.",
                "Android అనుమతితో వ్యక్తిగత నోటిఫికేషన్లు కనిపించవచ్చు. స్కానింగ్ ఆన్ చేసినప్పుడు మీరు ఎంచుకున్న యాప్‌లను మాత్రమే తనిఖీ చేస్తాం. పూర్తిగా ఆపడానికి సిస్టమ్ సెట్టింగ్స్‌లో అనుమతి తీసేయండి."), 14, subtle, false);
        toggle(controls, t("Monitor selected apps","ఎంచుకున్న యాప్‌ల స్కానింగ్"), "monitor", prefs.enabled(), false);
        status = label(controls, "", 16, accent, true);
        details = label(controls, "", 14, subtle, false);
        gap(controls, 10);
        button(controls, t("Manage warnings","హెచ్చరికల అనుమతి"), true, v -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED && !getPreferences(0).getBoolean("asked", false)) {
                getPreferences(0).edit().putBoolean("asked", true).apply();
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, ALERTS);
            } else {
                launch(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()), 0);
            }
        });
        gap(controls, 8);
        button(controls, t("Grant or revoke access","అనుమతి ఇవ్వండి లేదా తీసేయండి"), false,
                v -> launch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), 0));
        LinearLayout test = card(surface);
        label(test, t("Check this phone", "ఈ ఫోన్‌లో పరీక్షించండి"), 18, ink, true);
        label(test, t("Test the model and post a sample warning without reading notifications. This does not test access to other apps.",
                "మీ నోటిఫికేషన్లు చదవకుండా మోడల్‌తో నమూనా హెచ్చరికను పరీక్షించండి. ఇతర యాప్‌ల యాక్సెస్ ఇందులో పరీక్షించబడదు."), 14, subtle, false);
        gap(test, 8);
        TextView outcome = label(test, "", 15, ink, false);
        outcome.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        button(test, t("Run alert test", "హెచ్చరికను పరీక్షించండి"), false, v -> {
            final int token = revision;
            v.setEnabled(false);
            outcome.setText(t("Checking…", "పరీక్షిస్తున్నాం…"));
            worker.execute(() -> {
                boolean ok = Engine.selfTest(getApplicationContext());
                runOnUiThread(() -> {
                    if (isDestroyed() || revision != token) return;
                    v.setEnabled(true);
                    if (!ok) {
                        outcome.setTextColor(warning);
                        outcome.setText(t("Sample check failed. Do not rely on scanning.",
                                "నమూనా పరీక్ష విఫలమైంది. స్కానింగ్‌పై ఆధారపడకండి."));
                        return;
                    }
                    boolean posted = Alerts.post(this, prefs, Alerts.TEST);
                    outcome.setTextColor(posted ? accent : warning);
                    outcome.setText(posted
                            ? t("Sample checks passed. Look in the notification shade for the test alert.",
                                "నమూనా పరీక్షలు పూర్తయ్యాయి. నోటిఫికేషన్ ప్యానెల్‌లో హెచ్చరిక చూడండి.")
                            : t("Sample checks passed. Enable warnings above and try again.",
                                "నమూనా పరీక్షలు పూర్తయ్యాయి. పైన హెచ్చరికలు ఆన్ చేసి మళ్లీ ప్రయత్నించండి."));
                });
            });
        });
        LinearLayout sources = card(surface);
        label(sources, t("Choose sources","యాప్‌లు ఎంచుకోండి"), 18, ink, true);
        label(sources, t("Supported apps are listed even if not installed.",
                "ఇన్‌స్టాల్ చేయని యాప్‌లు కూడా జాబితాలో ఉంటాయి."), 14, subtle, false);
        for (int i = 0; i < Prefs.PACKAGES.length; i++) {
            String pkg = Prefs.PACKAGES[i];
            toggle(sources, Prefs.LABELS[i], "app:" + pkg, prefs.selected(pkg), false);
        }
        LinearLayout data = card(surface);
        label(data, t("Stored on this phone","ఫోన్‌లో సేవ్ అయ్యేవి"), 18, ink, true);
        label(data, t("Settings and counts only. No message history. Your keyboard, Android and source apps have their own privacy settings.",
                "సెట్టింగులు, సంఖ్యలు మాత్రమే. మెసేజ్ హిస్టరీ ఉంచం. కీబోర్డ్, Android, ఇతర యాప్‌లకు వేర్వేరు గోప్యతా సెట్టింగులు ఉంటాయి."), 14, subtle, false);
        gap(data, 8);
        button(data, t("Reset counts","లెక్కలు తొలగించండి"), false, v ->
                new AlertDialog.Builder(this).setMessage(t("Clear all counts?", "లెక్కలు తొలగించాలా?"))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (d, which) -> { prefs.reset(); show(0); }).show());
    }

    @Override void refresh() {
        if (page == 1 || status == null) return;
        boolean access = Build.VERSION.SDK_INT >= 27
                ? nm.isNotificationListenerAccessGranted(new ComponentName(this, Guard.class))
                : Guard.connected;
        boolean alerts = Alerts.enabled(nm);
        String title;
        if (!prefs.enabled()) title = t("Monitoring off", "స్కానింగ్ ఆఫ్‌లో ఉంది");
        else if (prefs.sources() == 0) title = t("Choose an app", "యాప్‌ను ఎంచుకోండి");
        else if (!access) title = t("Access required", "అనుమతి అవసరం");
        else if (!Guard.connected) title = t("Waiting for Android", "Android కనెక్షన్ కోసం వేచి ఉంది");
        else if (!alerts) title = t("Warnings muted", "హెచ్చరికలు ఆఫ్‌లో ఉన్నాయి");
        else title = t("Listener connected", "స్కానర్ కనెక్ట్ అయింది");
        status.setText(title);
        details.setText(t("Selected apps: ", "ఎంచుకున్న యాప్‌లు: ") + prefs.sources()
                + t("\nAccess: ", "\nఅనుమతి: ") + (access ? t("Granted","ఉంది") : t("Off","లేదు"))
                + t("  ·  Alerts: ", "  ·  హెచ్చరికలు: ") + (alerts ? t("On","ఆన్") : t("Off","ఆఫ్")));
        if (page == 0) {
            scans.setText(String.valueOf(prefs.count("total")));
            flags.setText(String.valueOf(prefs.count("flags")));
            missed.setText(String.valueOf(prefs.count("dropped") + prefs.count("failures")));
        }
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            main.postDelayed(this, 2000);
        }
    };
    @Override protected void onResume() {
        super.onResume();
        main.post(tick);
    }
    @Override protected void onPause() {
        main.removeCallbacks(tick);
        super.onPause();
    }
}
