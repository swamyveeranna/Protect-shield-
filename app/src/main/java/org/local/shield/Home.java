package org.local.shield;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.concurrent.*;

public final class Home extends Activity {
    private static final int QR = 11, ALERTS = 12;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private NotificationManager nm;
    private int page, revision;
    private int paper, surface, ink, subtle, accent, soft, warning;
    private LinearLayout root, content;
    private TextView status, details, scans, flags, missed, output;
    private EditText input;
    private Button analyze, pick;
    private boolean busy;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        nm = getSystemService(NotificationManager.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (saved != null) page = saved.getInt("page", 0);
        show(page);
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
    private String t(String en, String te) { return prefs.t(en, te); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(radius));
        bg.setColor(color);
        return bg;
    }
    private LinearLayout layout(LinearLayout parent, boolean horizontal) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (parent != null) parent.addView(l, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }
    private void gap(LinearLayout p, int size) {
        p.addView(new Space(this), new LinearLayout.LayoutParams(dp(size), dp(size)));
    }
    private LinearLayout card(int color) {
        LinearLayout c = layout(content, false);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(shape(color, 20));
        gap(content, 14);
        return c;
    }
    private TextView label(LinearLayout l, String s, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif" + (bold ? "-medium" : ""), Typeface.NORMAL));
        v.setPadding(0, dp(3), 0, dp(3));
        v.setLineSpacing(dp(1), 1f);
        l.addView(v, new LinearLayout.LayoutParams(-1, -2));
        return v;
    }
    private Button button(LinearLayout l, String s, boolean primary, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(50));
        b.setBackground(shape(primary ? 0xff006b5d : soft, 14));
        b.setTextColor(primary ? Color.WHITE : accent);
        b.setStateListAnimator(null);
        b.setPadding(dp(10), dp(9), dp(10), dp(9));
        b.setOnClickListener(action);
        l.addView(b, new LinearLayout.LayoutParams(-1, -2));
        return b;
    }
    private void toggle(LinearLayout l, String title, String key, boolean value, boolean redraw) {
        Switch sw = new Switch(this);
        sw.setText(title);
        sw.setTextColor(ink);
        sw.setTextSize(16);
        sw.setMinHeight(dp(54));
        sw.setSwitchPadding(dp(12));
        sw.setChecked(value);
        sw.setOnCheckedChangeListener((view, checked) -> {
            prefs.set(key, checked);
            if (redraw) show(page);
            else refresh();
        });
        l.addView(sw, new LinearLayout.LayoutParams(-1, -2));
    }
    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus != null) getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private void show(int target) {
        hideKeyboard();
        revision++;
        busy = false;
        if (input != null) input.setText("");
        input = null;
        status = null;
        output = null;
        page = target;
        boolean night = prefs.dark();
        paper = night ? 0xff0d1926 : 0xfff0f5f7;
        surface = night ? 0xff192b39 : Color.WHITE;
        ink = night ? 0xfff2fafb : 0xff102c40;
        subtle = night ? 0xffb2c4d2 : 0xff4d6678;
        soft = night ? 0xff16453f : 0xffdef5ee;
        accent = night ? 0xff89e5cd : 0xff006052;
        warning = night ? 0xffffc691 : 0xff9c3d12;
        Window w = getWindow();
        w.setStatusBarColor(paper);
        w.setNavigationBarColor(surface);
        if (Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        w.getDecorView().setSystemUiVisibility(night ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root = layout(null, false);
        root.setBackgroundColor(paper);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        content = layout(null, false);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        content.setPadding(dp(20), dp(22), dp(20), dp(20));
        TextView brand = label(content, "Protect Shield", 17, accent, true);
        brand.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_shield, 0, 0, 0);
        brand.setCompoundDrawablePadding(dp(10));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        gap(content, 12);
        String[] names = {t("Overview","హోమ్"), t("Scan","స్కాన్"), t("Privacy","గోప్యత")};
        if (page == 0) overview();
        else if (page == 1) scanner();
        else privacy();
        LinearLayout nav = layout(root, true);
        nav.setPadding(dp(10), dp(9), dp(10), dp(9));
        nav.setBackgroundColor(surface);
        for (int i = 0; i < names.length; i++) {
            int idx = i;
            Button tab = button(nav, names[i], i == page, v -> { if (page != idx) show(idx); });
            tab.setSelected(i == page);
            tab.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            if (i != page) {
                tab.setBackground(shape(surface, 12));
                tab.setTextColor(subtle);
            }
        }
        setContentView(root);
        root.requestApplyInsets();
        refresh();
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

    private void scanner() {
        label(content, t("Check a message","మెసేజ్ తనిఖీ"), 27, ink, true);
        label(content, t("English, Telugu and Roman Telugu examples. Links stay closed. Never paste real PINs or passwords.",
                "తెలుగు, ఇంగ్లీష్, Roman Telugu ఉదాహరణలు. లింక్‌లు తెరవదు. అసలు పిన్, పాస్‌వర్డ్ ఇక్కడ రాయొద్దు."), 15, subtle, false);
        gap(content, 14);
        LinearLayout box = card(surface);
        input = new EditText(this);
        input.setHint(t("Paste text or a link…","మెసేజ్ లేదా లింక్ ఇక్కడ పెట్టండి…"));
        input.setHintTextColor(subtle);
        input.setTextColor(ink);
        input.setTextSize(16);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setMinLines(4);
        input.setMaxLines(7);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        gap(box, 8);
        analyze = button(box, t("Scan offline","స్కాన్ చేయండి"), true, v -> {
            if (busy) return;
            if (input.length() == 0 || input.length() > Detector.LIMIT) {
                input.setError(t("Enter 1–4096 characters","1–4096 అక్షరాలు నమోదు చేయండి"));
                return;
            }
            check(input.getText().toString(), null);
        });
        gap(box, 8);
        pick = button(box, t("Choose a QR image","QR ఫొటో ఎంచుకోండి"), false, v -> {
            if (busy) return;
            Intent choose = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY, true);
            launch(choose, QR);
        });
        output = label(content, t("Results appear here. Nothing is saved to history.",
                "ఫలితం ఇక్కడ కనిపిస్తుంది. హిస్టరీలో సేవ్ చేయదు."), 16, ink, false);
        output.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    private void check(String text, Uri uri) {
        final int token = revision;
        hideKeyboard();
        busy = true;
        input.setText("");
        input.setEnabled(false);
        analyze.setEnabled(false);
        pick.setEnabled(false);
        output.setTextColor(ink);
        output.setText(t("Checking…", "తనిఖీ చేస్తున్నాం…"));
        worker.execute(() -> {
            Detector.Result result = null;
            try {
                String value = uri == null ? text : Qr.decode(getContentResolver(), uri);
                result = Engine.check(getApplicationContext(), value);
            } catch (Exception decodeFailed) {
                // The image may be unreadable, too large or not contain a QR.
            }
            Detector.Result answer = result;
            runOnUiThread(() -> {
                if (isDestroyed() || token != revision || page != 1) return;
                busy = false;
                input.setEnabled(true);
                analyze.setEnabled(true);
                pick.setEnabled(true);
                output.setTextColor(answer == null || answer.alert ? warning : ink);
                output.setText(answer == null ? t("Could not read QR. Choose a clear, cropped image.",
                        "QR చదవలేదు. స్పష్టమైన ఫొటో ఎంచుకోండి.") : explain(answer));
                output.requestRectangleOnScreen(new Rect(0, 0, output.getWidth(), output.getHeight()));
            });
        });
    }

    private String explain(Detector.Result result) {
        String why;
        switch (result.reason) {
            case SECRET: why = t("A code or password may be requested. Never give one to a caller.",
                    "OTP, పిన్ లేదా పాస్‌వర్డ్ అడుగుతున్నట్లు ఉంది. ఎవరికీ చెప్పకండి."); break;
            case PAYMENT: why = t("Payment request or payment link. Check the recipient and amount. You do not need a UPI PIN to receive money.",
                    "చెల్లింపు అభ్యర్థన లేదా పేమెంట్ లింక్. ఎవరికీ ఎంత పంపుతున్నారో చూడండి. డబ్బు అందుకోవడానికి UPI పిన్ అవసరం లేదు."); break;
            case URL: why = t("Unusual link format. Check the address in the official app.",
                    "లింక్ చిరునామా అసాధారణంగా ఉంది. అధికారిక యాప్‌లో తనిఖీ చేయండి."); break;
            case INSTALL: why = t("Software or remote access mentioned. Do not install apps on a stranger’s instructions.",
                    "యాప్ ఇన్‌స్టాల్ లేదా రిమోట్ యాక్సెస్ ప్రస్తావన ఉంది. తెలియని వ్యక్తి సూచనతో ఇన్‌స్టాల్ చేయొద్దు."); break;
            case PATTERN: why = t("The demo model found a suspicious combination of terms. Verify with the organization directly.",
                    "పదాల కలయిక అనుమానాస్పదంగా ఉంది. సంబంధిత సంస్థతో నేరుగా నిర్ధారించండి."); break;
            case LINK_ONLY: return t("Destination unverified. No reputation or redirect checks are available offline.",
                    "లింక్ గమ్యం నిర్ధారణ కాలేదు. వెబ్‌సైట్ నమ్మకాన్ని ఆఫ్‌లైన్‌లో నిర్ధారించలేం.");
            case LOW: return t("No strong signal. This does not guarantee safety.",
                    "బలమైన ప్రమాద సూచన కనిపించలేదు. ఇది సురక్షితం అని హామీ లేదు.");
            case ERROR: return t("Scan failed. Treat this message as unchecked.",
                    "స్కాన్ విఫలమైంది. మెసేజ్‌ను తనిఖీ చేయలేకపోయాం.");
            default: return t("Not enough context to assess. Verify independently.",
                    "తనిఖీకి తగిన సమాచారం లేదు. స్వయంగా నిర్ధారించుకోండి.");
        }
        return t("Use caution\n", "జాగ్రత్త\n") + why;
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

    private void launch(Intent intent, int request) {
        try {
            if (request == QR) startActivityForResult(intent, QR);
            else startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, t("This action is unavailable.", "ఈ సదుపాయం అందుబాటులో లేదు."), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int request, int code, Intent data) {
        super.onActivityResult(request, code, data);
        if (request == QR && code == RESULT_OK && data != null && data.getData() != null
                && page == 1 && !busy) check(null, data.getData());
    }

    private void refresh() {
        if (page == 1 || status == null) return;
        boolean access = Build.VERSION.SDK_INT >= 27
                ? nm.isNotificationListenerAccessGranted(new ComponentName(this, Guard.class))
                : Engine.connected;
        boolean alerts = Alerts.enabled(nm);
        String title;
        if (!prefs.enabled()) title = t("Monitoring off", "స్కానింగ్ ఆఫ్‌లో ఉంది");
        else if (prefs.sources() == 0) title = t("Choose an app", "యాప్‌ను ఎంచుకోండి");
        else if (!access) title = t("Access required", "అనుమతి అవసరం");
        else if (!Engine.connected) title = t("Waiting for Android", "Android కనెక్షన్ కోసం వేచి ఉంది");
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
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", page);
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() {
        revision++;
        worker.shutdownNow();
        super.onDestroy();
    }
}
