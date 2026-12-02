package com.arabickindle.sms2emailconditional;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;

public class MainActivity extends AppCompatActivity {
    private Prefs prefs;
    private MaterialSwitch enabled;
    private boolean binding;

    private final ActivityResultLauncher<String> askSms = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) { prefs.setEnabled(true); SendWorker.enqueue(this); }
                else Snackbar.make(findViewById(R.id.root), R.string.perm_denied, Snackbar.LENGTH_LONG)
                        .setAction(R.string.open_settings, v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null)))).show();
                refresh();
            });

    @Override protected void onCreate(Bundle b) {
        EdgeToEdge.enable(this);
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        prefs = new Prefs(this);
        Ui.insets(this, findViewById(R.id.header));
        enabled = findViewById(R.id.enabled);
        enabled.setOnCheckedChangeListener((v, on) -> { if (!binding) toggle(on); });
        findViewById(R.id.cardAccount).setOnClickListener(v -> startActivity(new Intent(this, AccountActivity.class)));
        findViewById(R.id.cardRules).setOnClickListener(v -> startActivity(new Intent(this, RulesActivity.class)));
        findViewById(R.id.cardLog).setOnClickListener(v -> startActivity(new Intent(this, LogActivity.class)));
        findViewById(R.id.menu).setOnClickListener(v -> {
            PopupMenu m = new PopupMenu(this, v);
            m.getMenu().add(R.string.privacy_policy);
            m.setOnMenuItemClickListener(i -> { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Ui.PRIVACY_URL))); return true; });
            m.show();
        });
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private boolean hasSms() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    private void toggle(boolean on) {
        if (!on) { prefs.setEnabled(false); refresh(); return; }
        if (!prefs.configured()) {
            refresh();
            startActivity(new Intent(this, AccountActivity.class));
            return;
        }
        if (hasSms()) { prefs.setEnabled(true); refresh(); return; }
        // Prominent disclosure before the runtime permission request.
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.disclosure_title)
                .setMessage(R.string.disclosure_text)
                .setCancelable(false)
                .setPositiveButton(R.string.agree, (d, w) -> { prefs.setDisclosureAccepted(); askSms.launch(Manifest.permission.RECEIVE_SMS); })
                .setNegativeButton(R.string.not_now, (d, w) -> refresh())
                .show();
    }

    private void refresh() {
        boolean on = prefs.enabled() && hasSms() && prefs.configured();
        binding = true; enabled.setChecked(on); binding = false;
        ((TextView) findViewById(R.id.statusTitle)).setText(on ? R.string.status_on : R.string.status_off);
        ((TextView) findViewById(R.id.statusText)).setText(on ? R.string.status_on_text
                : prefs.configured() ? R.string.status_off_text : R.string.status_need_account);
        ((TextView) findViewById(R.id.accountText)).setText(prefs.configured()
                ? getString(R.string.account_summary, prefs.user(), prefs.to()) : getString(R.string.account_none));
        int rules = Db.get(this).rules().size();
        ((TextView) findViewById(R.id.rulesText)).setText(getString(prefs.forwardAll() ? R.string.rules_summary_all : R.string.rules_summary_rules, rules));
        Db db = Db.get(this);
        ((TextView) findViewById(R.id.logText)).setText(getString(R.string.log_summary, db.count(Db.SENT), db.count(Db.PENDING), db.count(Db.FAILED)));
    }
}
