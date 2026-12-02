package com.arabickindle.sms2emailconditional;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/** Sends queued messages when the device is online; retries with back-off. */
public class SendWorker extends Worker {
    private static final int MAX_ATTEMPTS = 8;

    public SendWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }

    public static void enqueue(Context c) {
        OneTimeWorkRequest req = new OneTimeWorkRequest.Builder(SendWorker.class)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(c).enqueueUniqueWork("send", ExistingWorkPolicy.APPEND_OR_REPLACE, req);
    }

    @NonNull @Override public Result doWork() {
        Context c = getApplicationContext();
        Prefs prefs = new Prefs(c);
        Db db = Db.get(c);
        boolean retry = false;
        for (Db.Entry e : db.log(Db.PENDING, 50)) {
            if (!prefs.configured()) { db.setStatus(e.id, Db.PENDING, c.getString(R.string.err_no_account)); return Result.success(); }
            try {
                String subject = c.getString(R.string.mail_subject, e.sender);
                String body = e.body + "\n\n— " + c.getString(R.string.mail_footer, e.sender,
                        DateFormat.getDateTimeInstance().format(new Date(e.time)));
                Mailer.send(prefs, e.email, subject, body);
                db.setStatus(e.id, Db.SENT, null);
            } catch (Exception ex) {
                String msg = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                boolean last = e.attempts + 1 >= MAX_ATTEMPTS;
                db.setStatus(e.id, last ? Db.FAILED : Db.PENDING, msg);
                if (!last) retry = true;
            }
        }
        return retry ? Result.retry() : Result.success();
    }
}
