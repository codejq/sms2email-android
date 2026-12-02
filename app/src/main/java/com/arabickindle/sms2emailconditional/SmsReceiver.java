package com.arabickindle.sms2emailconditional;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Receives incoming SMS (RECEIVE_SMS) and queues one email per matching destination. */
public class SmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) return;
        Prefs prefs = new Prefs(context);
        if (!prefs.enabled()) return;

        // Join multi-part messages per sender.
        Map<String, StringBuilder> bySender = new LinkedHashMap<>();
        for (SmsMessage m : Telephony.Sms.Intents.getMessagesFromIntent(intent)) {
            if (m == null) continue;
            String from = m.getDisplayOriginatingAddress();
            bySender.computeIfAbsent(from == null ? "" : from, k -> new StringBuilder()).append(m.getDisplayMessageBody());
        }
        queue(context, bySender);
    }

    static void queue(Context context, Map<String, StringBuilder> bySender) {
        Prefs prefs = new Prefs(context);
        Db db = Db.get(context);
        boolean any = false;
        for (Map.Entry<String, StringBuilder> e : bySender.entrySet()) {
            String from = e.getKey(), body = e.getValue().toString();
            Set<String> to = new LinkedHashSet<>();
            for (Db.Rule r : db.rules()) if (r.matches(from, body) && !r.email.trim().isEmpty()) to.add(r.email.trim());
            if (to.isEmpty() && prefs.forwardAll() && !prefs.to().isEmpty()) to.add(prefs.to());
            for (String email : to) { db.addPending(from, body, email); any = true; }
        }
        if (any) SendWorker.enqueue(context);
    }
}
