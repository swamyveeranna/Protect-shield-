package org.local.shield;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

/** This edition only processes explicit input. Sharing fills the editor without starting a scan. */
public final class Home extends ScannerActivity {
    @Override int initialPage() { return 0; }

    @Override String[] tabLabels() {
        return new String[]{t("Scan", "స్కాన్"), t("Settings", "సెట్టింగులు")};
    }

    @Override void renderPage() {
        if (page == 0) {
            scanner();
            gap(content, 14);
            label(content, t("Manual checks only. No notification access or background monitoring.",
                    "మీరు ఎంచుకున్న వాటిని మాత్రమే పరీక్షిస్తుంది. నోటిఫికేషన్లు చదవదు. బ్యాక్‌గ్రౌండ్ స్కానింగ్ లేదు."),
                    14, subtle, false);
            return;
        }
        LinearLayout display = card(surface);
        toggle(display, "తెలుగు / Telugu", "te", telugu(), true);
        toggle(display, t("Dark mode", "డార్క్ మోడ్"), "dark", settings.getBoolean("dark", false), true);
        LinearLayout guide = card(surface);
        label(guide, t("Check a message from another app", "ఇతర యాప్‌లోని మెసేజ్‌ను పరీక్షించండి"), 18, ink, true);
        label(guide, t("Select plain text and choose Share → Protect Shield Scanner. Review it, remove any private details, then tap Scan offline. You can also paste a link or choose a saved QR image.",
                "వచనాన్ని ఎంచుకుని Share → Protect Shield Scanner నొక్కండి. వ్యక్తిగత వివరాలు తొలగించి స్కాన్ చేయండి. లింక్ పేస్ట్ చేయవచ్చు లేదా QR ఫొటో ఎంచుకోవచ్చు."), 15, subtle, false);
        label(guide, t("Privacy", "గోప్యత"), 18, ink, true);
        label(guide, t("Only theme and language are saved. No access to notifications, SMS, contacts or Internet. Your keyboard and the sharing app have their own privacy settings.",
                "భాష, థీమ్ మాత్రమే సేవ్ అవుతాయి. నోటిఫికేషన్లు, SMS, కాంటాక్ట్‌లు, ఇంటర్నెట్‌కు అనుమతులు లేవు. కీబోర్డ్, ఇతర యాప్‌లకు వేర్వేరు సెట్టింగులు ఉంటాయి."), 15, subtle, false);
        label(guide, t("This is a research demo. It can miss scams or flag legitimate messages. Verify any payment through your bank.",
                "ఇది పరిశోధన కోసం చేసిన డెమో. తప్పులు జరగవచ్చు. చెల్లింపులను బ్యాంకుతో నిర్ధారించండి."), 14, warning, false);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (saved == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            acceptShare(getIntent());
        }
        // Preserve the launch action, component, categories and flags for lifecycle tracking.
        getIntent().replaceExtras((Bundle) null);
        getIntent().setClipData(null);
    }

    @Override protected void onNewIntent(Intent incoming) {
        super.onNewIntent(incoming);
        if (Intent.ACTION_SEND.equals(incoming.getAction())) {
            show(initialPage());
            acceptShare(incoming);
        }
        // Do not retain the incoming share in the activity.
    }

    private void acceptShare(Intent incoming) {
        if (!Intent.ACTION_SEND.equals(incoming.getAction())) return;
        if ("text/plain".equals(incoming.getType())) {
            try {
                CharSequence raw = incoming.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (raw != null && raw.length() <= Detector.LIMIT && !raw.toString().trim().isEmpty()) {
                    // Discard styling and clickable spans. Never open data URIs or streams.
                    input.setText(raw.toString());
                    output.setText(t("Review the shared text, then tap Scan offline.",
                            "పంచుకున్న వచనాన్ని తనిఖీ చేసి స్కాన్ చేయండి."));
                    return;
                }
            } catch (RuntimeException malformed) {
                // Ignore invalid extras; do not include the payload in a log or error.
            }
        }
        output.setText(t("Share plain text of up to 4,096 characters.", "4,096 అక్షరాల వరకు వచనం మాత్రమే పంపండి."));
    }
}
