package com.arabickindle.sms2emailconditional;

import android.content.Context;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Checks new messages against the rules and queues one email per matching destination. */
final class Forwarder {
    private Forwarder() { }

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
