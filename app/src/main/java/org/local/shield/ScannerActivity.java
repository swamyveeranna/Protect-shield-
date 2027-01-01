package org.local.shield;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.concurrent.*;

/** Shared, foreground-only text and QR interface. No access to other apps. */
abstract class ScannerActivity extends Activity {
    private static final int QR = 11;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    SharedPreferences settings;
    int page, revision;
    int paper, surface, ink, subtle, accent, soft, warning;
    private LinearLayout root;
    LinearLayout content;
    TextView output;
    EditText input;
    private Button analyze, pick;
    private boolean busy;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        settings = getSharedPreferences("counts", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setup();
        show(saved == null ? initialPage() : saved.getInt("page", initialPage()));
    }

    abstract int initialPage();
    abstract String[] tabLabels();
    abstract void renderPage();
    void setup() {}
    void refresh() {}
    void updateSetting(String key, boolean value) {
        settings.edit().putBoolean(key, value).apply();
    }

    final int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
    final boolean telugu() {
        return settings.getBoolean("te", java.util.Locale.getDefault().getLanguage().equals("te"));
    }
    final String t(String en, String te) { return telugu() ? te : en; }
    final GradientDrawable shape(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(radius));
        bg.setColor(color);
        return bg;
    }
    final LinearLayout layout(LinearLayout parent, boolean horizontal) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (parent != null) parent.addView(l, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }
    final void gap(LinearLayout p, int size) {
        p.addView(new Space(this), new LinearLayout.LayoutParams(dp(size), dp(size)));
    }
    final LinearLayout card(int color) {
        LinearLayout c = layout(content, false);
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        c.setBackground(shape(color, 20));
        gap(content, 14);
        return c;
    }
    final TextView label(LinearLayout l, String s, int size, int color, boolean bold) {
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
    final Button button(LinearLayout l, String s, boolean primary, View.OnClickListener action) {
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
    final void toggle(LinearLayout l, String title, String key, boolean value, boolean redraw) {
        Switch sw = new Switch(this);
        sw.setText(title);
        sw.setTextColor(ink);
        sw.setTextSize(16);
        sw.setMinHeight(dp(54));
        sw.setSwitchPadding(dp(12));
        sw.setChecked(value);
        sw.setOnCheckedChangeListener((view, checked) -> {
            updateSetting(key, checked);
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

    final void show(int target) {
        hideKeyboard();
        revision++;
        busy = false;
        if (input != null) input.setText("");
        input = null;
        output = null;
        page = target;
        boolean night = settings.getBoolean("dark", false);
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
        TextView brand = label(content, getString(R.string.app_name), 17, accent, true);
        brand.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_shield, 0, 0, 0);
        brand.setCompoundDrawablePadding(dp(10));
        brand.setGravity(Gravity.CENTER_VERTICAL);
        gap(content, 12);
        String[] names = tabLabels();
        renderPage();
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

    final void scanner() {
        label(content, t("Check a message","మెసేజ్ తనిఖీ"), 27, ink, true);
        label(content, t("English, Telugu and Roman Telugu examples. Links stay closed. Never paste real PINs or passwords.",
                "తెలుగు, ఇంగ్లీష్, Roman Telugu ఉదాహరణలు. లింక్‌లు తెరవదు. అసలు పిన్, పాస్‌వర్డ్ ఇక్కడ రాయొద్దు."), 15, subtle, false);
        gap(content, 14);
        LinearLayout box = card(surface);
        input = new EditText(this);
        input.setId(R.id.message);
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
        analyze.setId(R.id.scan);
        gap(box, 8);
        pick = button(box, t("Choose a QR image","QR ఫొటో ఎంచుకోండి"), false, v -> {
            if (busy) return;
            Intent choose = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_LOCAL_ONLY, true);
            launch(choose, QR);
        });
        output = label(content, t("Results appear here. Nothing is saved to history.",
                "ఫలితం ఇక్కడ కనిపిస్తుంది. హిస్టరీలో సేవ్ చేయదు."), 16, ink, false);
        output.setId(R.id.result);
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
                if (isDestroyed() || token != revision || input == null) return;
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

    final void launch(Intent intent, int request) {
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
                && input != null && !busy) check(null, data.getData());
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
