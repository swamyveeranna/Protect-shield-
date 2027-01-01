package org.local.shield;

import android.content.Context;
import ai.onnxruntime.*;
import java.io.*;
import java.util.*;

/** One process-lifetime CPU session. Call only from worker threads. */
final class Engine {
    private static Detector detector;
    private static OrtSession session;
    static volatile boolean connected;

    static synchronized Detector.Result check(Context context, String text) {
        try {
            if (detector == null) detector = new Detector(context.getAssets().open("features.tsv"));
            return detector.assess(text, x -> predict(context, x));
        } catch (Exception | LinkageError unavailable) {
            return new Detector.Result(Detector.Reason.ERROR);
        }
    }

    private static float predict(Context context, float[] x) throws Exception {
        OrtEnvironment env = OrtEnvironment.getEnvironment();
        if (session == null) {
            try (InputStream in = context.getAssets().open("guard.onnx.b64");
                 BufferedReader reader = new BufferedReader(new InputStreamReader(in, "US-ASCII"));
                 OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
                byte[] data = java.util.Base64.getDecoder().decode(reader.readLine());
                options.setIntraOpNumThreads(1);
                session = env.createSession(data, options);
            }
        }
        try (OnnxTensor tensor = OnnxTensor.createTensor(env, new float[][] {x});
             OrtSession.Result out = session.run(Collections.singletonMap("x", tensor))) {
            return ((float[][]) out.get(0).getValue())[0][0];
        }
    }

    /** Forced model decision, explicit request and caution using only invented text. */
    static boolean selfTest(Context context) {
        return check(context, "Urgent verify bank account https://test.invalid").reason == Detector.Reason.PATTERN
                && check(context, "మీ ఓటీపీ ఎవరికీ చెప్పకండి").reason == Detector.Reason.LOW
                && check(context, "UPI PIN pampandi").reason == Detector.Reason.SECRET;
    }
}
