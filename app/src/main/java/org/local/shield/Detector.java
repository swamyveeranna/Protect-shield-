package org.local.shield;

import java.io.*;
import java.net.IDN;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Android-independent feature extraction and local decision policy. */
final class Detector {
    static final int LIMIT = 4096;
    private static final String[] ORDER = {"link", "rush", "account", "secret", "request",
            "reward", "threat", "caution", "upi", "money", "install", "receipt"};
    private static final Pattern BREAK = Pattern.compile(
            "[\\n;!?।]+|\\.\\s+|\\s+(?:but|however|instead|kaani|kani|కానీ|కాని)\\s+");
    private static final Pattern INVISIBLE = Pattern.compile("[\u200b-\u200f\u202a-\u202e\u2060\ufeff]");
    private static final Pattern RECEIVE = Pattern.compile(
            "receive|refund|cashback|డబ్బు పొంద|డబ్బు రావా|రిఫండ్|dabbu (?:rava|pond)");
    private static final Pattern QR = Pattern.compile("scan|స్కాన్");
    private static final Pattern LINK = Pattern.compile("(?:https?://|www\\.)[^\\s<>]+");
    private static final Pattern UPI = Pattern.compile("(?:^|\\s)upi://pay\\?");
    private static final Pattern PAYMENT = Pattern.compile("collect request|processing fee|pay a fee");
    private final Pattern[] rules = new Pattern[ORDER.length];

    interface Scorer { float predict(float[] features) throws Exception; }
    enum Reason { SECRET, PAYMENT, URL, INSTALL, PATTERN, UNCERTAIN, LINK_ONLY, LOW, ERROR }
    static final class Result {
        final Reason reason;
        final boolean alert;
        Result(Reason reason) {
            this.reason = reason;
            alert = reason == Reason.SECRET || reason == Reason.PAYMENT || reason == Reason.URL
                    || reason == Reason.INSTALL || reason == Reason.PATTERN;
        }
    }

    Detector(InputStream stream) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (int i = 0; i < rules.length; i++) {
                String line = reader.readLine();
                if (line == null || !line.startsWith(ORDER[i] + "\t")) throw new IOException("Feature order");
                rules[i] = Pattern.compile(line.substring(line.indexOf('\t') + 1));
            }
            if (reader.readLine() != null) throw new IOException("Unexpected feature");
        }
    }

    private static String normalize(String raw) {
        String s = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return INVISIBLE.matcher(s).replaceAll("").replace('’', '\'');
    }

    float[] features(String raw) {
        String text = normalize(raw).replaceAll("\\s+", " ");
        float[] result = new float[rules.length];
        for (int i = 0; i < rules.length; i++) result[i] = rules[i].matcher(text).find() ? 1 : 0;
        return result;
    }

    // No URL is opened or resolved. Warn about syntax, never certify a domain.
    private static boolean suspiciousUrl(String token) {
        if (token.length() > 2048) return true;
        try {
            URI u = URI.create(token.startsWith("www.") ? "https://" + token : token);
            String authority = u.getRawAuthority();
            if (authority == null || authority.contains("@") || authority.contains("%")) return true;
            String host = authority.replaceFirst(":\\d+$", "").replaceFirst("\\.$", "");
            if (host.startsWith("[") || host.matches("[0-9.]+")) return true;
            String ascii = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES);
            return ascii.startsWith("xn--") || ascii.contains(".xn--");
        } catch (IllegalArgumentException malformed) {
            return true;
        }
    }

    Result assess(String raw, Scorer scorer) throws Exception {
        if (raw == null || raw.trim().isEmpty() || raw.length() > LIMIT)
            return new Result(Reason.UNCERTAIN);
        String text = normalize(raw);
        Matcher urls = LINK.matcher(text);
        boolean hasLink = false;
        while (urls.find()) {
            hasLink = true;
            if (suspiciousUrl(urls.group())) return new Result(Reason.URL);
        }
        if (UPI.matcher(text).find()) return new Result(Reason.PAYMENT);
        // A caution in a different sentence must not override a new request.
        for (String clause : BREAK.split(text)) {
            if (!rules[3].matcher(clause).find() && !rules[9].matcher(clause).find()
                    && !rules[10].matcher(clause).find()) continue;
            float[] c = features(clause);
            if (c[7] == 1) continue;
            if (c[3] == 1 && c[4] == 1) return new Result(Reason.SECRET);
            if ((QR.matcher(clause).find() && RECEIVE.matcher(clause).find()) ||
                    (c[9] == 1 && (c[5] == 1 || (c[8] == 1 && PAYMENT.matcher(clause).find()))))
                return new Result(Reason.PAYMENT);
            if (c[10] == 1 && (c[2] == 1 || c[0] == 1 || c[5] == 1))
                return new Result(Reason.INSTALL);
        }
        float[] x = features(text);
        float risk = scorer.predict(x);
        if (!Float.isFinite(risk) || risk < 0 || risk > 1) throw new IOException("Invalid score");
        if (risk >= .80f) return new Result(Reason.PATTERN);
        if (hasLink) return new Result(Reason.LINK_ONLY);
        for (float feature : x) if (feature == 1) return new Result(Reason.LOW);
        return new Result(Reason.UNCERTAIN);
    }
}
