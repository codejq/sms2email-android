package com.arabickindle.sms2emailconditional;

import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class LogActivity extends AppCompatActivity {
    private Db db;
    private RecyclerView list;

    @Override protected void onCreate(Bundle b) {
        EdgeToEdge.enable(this);
        super.onCreate(b);
        setContentView(R.layout.activity_list);
        Ui.toolbar(this, R.string.log);
        db = Db.get(this);
        ((TextView) findViewById(R.id.intro)).setText(R.string.log_intro);
        MaterialToolbar t = findViewById(R.id.toolbar);
        t.getMenu().add(Menu.NONE, 1, Menu.NONE, R.string.clear_log);
        t.setOnMenuItemClickListener(i -> { db.clearLog(); load(); return true; });
        MaterialButton retry = findViewById(R.id.action);
        retry.setText(R.string.retry_failed);
        retry.setOnClickListener(v -> { db.retryFailed(); SendWorker.enqueue(this); load(); });
        list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        load();
    }

    @Override protected void onResume() { super.onResume(); load(); }

    private void load() {
        List<Db.Entry> items = db.log(null, 300);
        TextView empty = findViewById(R.id.empty);
        empty.setText(R.string.no_log);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        findViewById(R.id.action).setVisibility(db.count(Db.FAILED) > 0 ? View.VISIBLE : View.GONE);
        list.setAdapter(new RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) {
                return new RecyclerView.ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_row, p, false)) { };
            }
            @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int i) {
                Db.Entry e = items.get(i);
                View v = h.itemView;
                ((TextView) v.findViewById(R.id.title)).setText(e.sender);
                TextView badge = v.findViewById(R.id.badge);
                int bg, label;
                if (Db.SENT.equals(e.status)) { bg = R.color.ok; label = R.string.st_sent; }
                else if (Db.FAILED.equals(e.status)) { bg = R.color.bad; label = R.string.st_failed; }
                else { bg = R.color.accent; label = R.string.st_pending; }
                badge.setText(label); badge.setBackgroundColor(getColor(bg));
                String when = DateUtils.getRelativeTimeSpanString(e.time).toString();
                String line = getString(R.string.to_line, e.email, when);
                if (e.error != null && !Db.SENT.equals(e.status)) line += "\n" + e.error;
                ((TextView) v.findViewById(R.id.line1)).setText(line);
                ((TextView) v.findViewById(R.id.line2)).setText(e.body);
            }
            @Override public int getItemCount() { return items.size(); }
        });
    }
}
