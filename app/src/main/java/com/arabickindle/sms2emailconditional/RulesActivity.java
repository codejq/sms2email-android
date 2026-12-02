package com.arabickindle.sms2emailconditional;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class RulesActivity extends AppCompatActivity {
    private Db db;
    private RecyclerView list;

    @Override protected void onCreate(Bundle b) {
        EdgeToEdge.enable(this);
        super.onCreate(b);
        setContentView(R.layout.activity_list);
        Ui.toolbar(this, R.string.rules);
        db = Db.get(this);
        Prefs prefs = new Prefs(this);
        ((TextView) findViewById(R.id.intro)).setText(R.string.rules_intro);
        MaterialSwitch all = findViewById(R.id.forwardAll);
        all.setVisibility(View.VISIBLE);
        all.setChecked(prefs.forwardAll());
        all.setOnCheckedChangeListener((v, on) -> prefs.setForwardAll(on));
        MaterialButton add = findViewById(R.id.action);
        add.setText(R.string.add_rule);
        add.setOnClickListener(v -> edit(new Db.Rule()));
        list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        load();
    }

    private void load() {
        List<Db.Rule> rules = db.rules();
        TextView empty = findViewById(R.id.empty);
        empty.setText(R.string.no_rules);
        empty.setVisibility(rules.isEmpty() ? View.VISIBLE : View.GONE);
        list.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_row, p, false)) { };
            }
            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int i) {
                Db.Rule r = rules.get(i);
                View v = h.itemView;
                ((TextView) v.findViewById(R.id.title)).setText(TextUtils.isEmpty(r.name) ? r.email : r.name);
                TextView badge = v.findViewById(R.id.badge);
                badge.setText("→ " + r.email);
                badge.setTextColor(getColor(R.color.brand));
                ((TextView) v.findViewById(R.id.line1)).setText(getString(R.string.rule_from, TextUtils.isEmpty(r.sender) ? getString(R.string.rule_any) : r.sender));
                ((TextView) v.findViewById(R.id.line2)).setText(getString(R.string.rule_contains, TextUtils.isEmpty(r.text) ? getString(R.string.rule_any) : r.text));
                v.setOnClickListener(x -> edit(r));
            }
            @Override public int getItemCount() { return rules.size(); }
        });
    }

    private void edit(Db.Rule r) {
        View form = LayoutInflater.from(this).inflate(R.layout.dialog_rule, null);
        TextInputEditText name = form.findViewById(R.id.name), sender = form.findViewById(R.id.sender),
                text = form.findViewById(R.id.text), email = form.findViewById(R.id.email);
        name.setText(r.name); sender.setText(r.sender); text.setText(r.text); email.setText(r.email);
        MaterialAlertDialogBuilder d = new MaterialAlertDialogBuilder(this)
                .setTitle(r.id == 0 ? R.string.add_rule : R.string.rules).setView(form)
                .setPositiveButton(R.string.save, null).setNegativeButton(R.string.cancel, null);
        if (r.id != 0) d.setNeutralButton(R.string.delete, (x, w) -> { db.deleteRule(r.id); load(); });
        AlertDialog dlg = d.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String e = email.getText() == null ? "" : email.getText().toString().trim();
            if (!e.contains("@")) { email.setError(getString(R.string.fill_required)); return; }
            r.name = str(name); r.sender = str(sender); r.text = str(text); r.email = e;
            db.saveRule(r); load(); dlg.dismiss();
        });
    }

    private static String str(TextInputEditText t) { return t.getText() == null ? "" : t.getText().toString().trim(); }
}
