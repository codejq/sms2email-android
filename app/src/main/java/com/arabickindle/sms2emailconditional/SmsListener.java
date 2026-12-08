package com.arabickindle.sms2emailconditional;

import android.app.Notification;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads incoming text messages from the notifications of the messaging app
 * (Google Messages, Samsung Messages, or whichever app is the default SMS app).
 * Every other app's notifications are ignored. No SMS permission is used:
 * the app never touches the SMS inbox, never sends SMS and never calls.
 */
public class SmsListener extends NotificationListenerService {
    static final String GOOGLE = "com.google.android.apps.messaging", SAMSUNG = "com.samsung.android.messaging";

    private boolean messagingApp(String pkg) {
        if (GOOGLE.equals(pkg) || SAMSUNG.equals(pkg)) return true;
        String def = Telephony.Sms.getDefaultSmsPackage(this);
        return def != null && def.equals(pkg);
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        String pkg = sbn.getPackageName();
        // Debug builds also accept "adb shell cmd notification post" (emulator tests).
        boolean demo = (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && "com.android.shell".equals(pkg);
        if (!demo && !messagingApp(pkg)) return;
        Prefs prefs = new Prefs(this);
        if (!prefs.enabled()) return;
        Notification n = sbn.getNotification();
        if ((n.flags & (Notification.FLAG_GROUP_SUMMARY | Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0) return;

        Db db = Db.get(this);
        Map<String, StringBuilder> fresh = new LinkedHashMap<>();
        NotificationCompat.MessagingStyle style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n);
        if (style != null && !style.getMessages().isEmpty()) {
            CharSequence conv = style.getConversationTitle();
            String self = key(style.getUser());
            for (NotificationCompat.MessagingStyle.Message m : style.getMessages()) {
                Person p = m.getPerson();
                if (p == null || (self != null && self.equals(key(p)))) continue;   // the user's own reply
                String from = p.getName() != null ? p.getName().toString()
                        : conv != null ? conv.toString() : str(n.extras, Notification.EXTRA_TITLE);
                String text = m.getText() == null ? "" : m.getText().toString();
                long time = m.getTimestamp() > 0 ? m.getTimestamp() : sbn.getPostTime();
                add(db, fresh, pkg, from, text, time);
            }
        } else {
            Bundle x = n.extras;
            String from = str(x, Notification.EXTRA_TITLE);
            String big = str(x, Notification.EXTRA_BIG_TEXT);
            String text = big.isEmpty() ? str(x, Notification.EXTRA_TEXT) : big;
            if (!from.isEmpty()) add(db, fresh, pkg, from, text, sbn.getPostTime());
        }
        if (!fresh.isEmpty()) Forwarder.queue(this, fresh);
    }

    private static void add(Db db, Map<String, StringBuilder> out, String pkg, String from, String text, long time) {
        if (text.trim().isEmpty()) return;
        // Only messages from the last day, each once (apps re-post the whole conversation).
        if (System.currentTimeMillis() - time > 24L * 3600 * 1000) return;
        if (!db.firstTime(pkg + "|" + from + "|" + time + "|" + text.hashCode())) return;
        StringBuilder sb = out.get(from);
        if (sb == null) out.put(from, new StringBuilder(text));
        else sb.append('\n').append(text);
    }

    private static String key(Person p) {
        if (p == null) return null;
        if (p.getKey() != null) return p.getKey();
        return p.getName() == null ? null : p.getName().toString();
    }

    private static String str(Bundle b, String k) { CharSequence s = b.getCharSequence(k); return s == null ? "" : s.toString(); }
}
