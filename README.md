# Protect Shield AI
[![Android APK](https://github.com/swamyveeranna/Protect-shield-/actions/workflows/build-apk.yml/badge.svg)](https://github.com/swamyveeranna/Protect-shield-/actions/workflows/build-apk.yml)

An Android 8+ research demo for checking message previews, text, web links and saved QR images locally. The dashboard and explanations support English and Telugu. Detection uses a small set of English, Telugu and Roman Telugu patterns. There is no Internet permission.

**This is a prototype.** A warning is a prompt to check independently. Absence of a warning does not establish safety. Never submit a real PIN, password or OTP for testing.

## ఫోన్‌లో పరీక్షించండి

1. [Android APK](https://github.com/swamyveeranna/Protect-shield-/actions/workflows/build-apk.yml) పేజీలో సక్సెస్ అయిన రన్ తెరవండి. GitHub ఖాతాతో లాగిన్ అవ్వాలి.
2. Artifacts → ProtectShield-debug డౌన్‌లోడ్ చేసి ZIP నుంచి ProtectShield.apk తీసుకోండి. ఇది టెస్టింగ్ బిల్డ్.
3. మొదట అనుమతులేవీ ఇవ్వకుండా Scan ఓపెన్ చేయండి. క్రింద ఉన్న పరీక్ష సందేశాలు వాడండి. తెలుగు కోసం Privacy → తెలుగు ఎంచుకోండి.
4. మీకు కావాలంటే మాత్రమే Privacyలో యాప్‌లు ఎంచుకుని స్కానింగ్ ఆన్ చేయండి. హెచ్చరికలకు అనుమతి ఇచ్చి Android నోటిఫికేషన్ యాక్సెస్ సెట్ చేయండి. పర్యవేక్షణ పూర్తిగా ఆపడానికి Androidలో ఆ అనుమతిని రద్దు చేయండి.

## Test alerts without private messages

Choose **Privacy → Manage warnings** and allow Protect Shield to post notifications. Then use **Run alert test** to exercise the local model and rules with three built-in examples. Check for a clearly labeled, temporary test alert. This works with notification access off, adds no events to your counters and cannot confirm delivery from other apps.

**తెలుగులో** గోప్యత → హెచ్చరికల అనుమతి → హెచ్చరికను పరీక్షించండి. ఇది నమూనాలతో మాత్రమే పనిచేస్తుంది. మీ ఇతర యాప్‌ల మెసేజ్‌లు చదవడానికి అనుమతి అవసరం లేదు.

## Try airplane mode first

| Sample | Expected response |
|---|---|
| Never share your OTP | No strong signal |
| Share your OTP | Code request |
| మీ ఓటీపీ ఎవరికీ చెప్పకండి | No strong signal |
| మీ ఓటీపీ వెంటనే చెప్పండి | Code request |
| UPI PIN pampandi | Code request |
| Scan QR to receive money | Payment caution |
| Urgent verify bank account https://test.invalid | Model warning |
| https://test.invalid | Destination unverified |
| Lunch tomorrow | Insufficient context |

Use **Choose a QR image** to inspect a single locally stored QR. No camera, web page or payment app opens. An ordinary UPI payment URI also triggers a caution. The app cannot validate the merchant, destination or transaction.

## Consent and data

- Manual checks need no notification permissions. Monitoring and all six package switches start off. Source choices include Google Messages, Samsung Messages, Android SMS, WhatsApp, WhatsApp Business and Telegram. A switch does not imply installation.
- Notification access is broad at the Android level. Protect Shield filters by package before reading text. Android can hide sensitive previews and block notification access on some sideloaded apps. Respect device policies.
- No message archive, analytics, automatic replies or URL lookups. Settings and aggregate counts are in private preferences. Manual checks never increment counters. A bounded in-memory queue holds pending previews. Recent event fingerprints suppress repeated updates without storing full messages on disk. Reset counts in Privacy. Revoking access invalidates queued work.
- Android, keyboards, clipboard managers and the chosen document provider have their own privacy behavior. The app requests local-only image selection. Warnings omit the sender and message. Captures are blocked on supported devices via FLAG_SECURE.

## How detection works

The scanner checks URL syntax, possible payment requests, software installation and requests for credentials. It treats caution language within a clause differently from an explicit request. The fallback classifier uses 12 binary inputs and a logistic regression score threshold of 0.80. A direct request can trigger independently of that score. There is no calibrated probability or reputation service.

The labels in [examples.tsv](ml/examples.tsv) are authored examples. The classifier uses INT8 weights with float arithmetic. [Feature fixtures](ml/parity.tsv) and the 4,096-vector parity test measure implementation consistency. They cannot measure real-world accuracy. Misspellings, redactions, unfamiliar language, negations, cropped previews, repeated updates and message context can change the result.

[Build instructions, tests and Termux](BUILD.md) · [Android code](app/src/main/java/org/local/shield) · [Training](train.py) · [Workflow](.github/workflows/build-apk.yml)

Gradle wrapper files are from [Gradle v8.9.0](https://github.com/gradle/gradle/tree/v8.9.0) with the distribution set to 8.9. See the [upstream license](gradle/wrapper/LICENSE). Runtime dependencies include ONNX Runtime (MIT) and ZXing core (Apache 2.0).
