# SMS 2 Email (Android)

Forwards incoming SMS to email through your own email account (Gmail, Outlook, Yahoo, Zoho or any SMTP server), with optional routing rules by sender or text.

- Package: `com.arabickindle.sms2emailconditional` · published on Google Play by **quantum-billing.com** (Quantum Billing, LLC)
- No SMS permission (3.1+): reads new texts from the messaging app's notifications via a NotificationListenerService (Google Messages, Samsung Messages, default SMS app only); never reads the inbox, sends SMS or calls. Password encrypted with the Android Keystore.
- Website & privacy policy: https://codejq.github.io/sms2email-android/

CI (`.github/workflows/android.yml`) builds a signed AAB/APK on every push; run it manually with *screenshots* to capture store screenshots and a demo video on an emulator.
