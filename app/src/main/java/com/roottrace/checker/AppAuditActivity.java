package com.roottrace.checker;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppAuditActivity extends AppCompatActivity {

    private ThemeConfig themeConfig;
    private TextView tvAuditStatus;
    private RecyclerView rvAudit;
    private AuditAdapter adapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_audit);

        themeConfig = ThemeConfig.load(this);
        LinearLayout root = findViewById(R.id.appAuditRoot);
        root.setBackgroundColor(themeConfig.bgColor);
        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(themeConfig.bgColor);
            window.setNavigationBarColor(themeConfig.bgColor);
        }

        tvAuditStatus = findViewById(R.id.tvAuditStatus);
        tvAuditStatus.setTextColor(themeConfig.textSecondaryColor);
        rvAudit = findViewById(R.id.rvAppAudit);
        rvAudit.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AuditAdapter();
        rvAudit.setAdapter(adapter);

        findViewById(R.id.btnAuditRescan).setOnClickListener(v -> runAudit());
        runAudit();
    }

    private void runAudit() {
        tvAuditStatus.setText(R.string.audit_scanning);
        executor.execute(() -> {
            List<AppAuditResult> results = AppAuditInspector.scan(getApplicationContext());
            runOnUiThread(() -> {
                adapter.submit(results);
                tvAuditStatus.setText(getString(R.string.audit_count_fmt, results.size()));
            });
        });
    }

    class AuditAdapter extends RecyclerView.Adapter<AuditAdapter.VH> {
        private final List<AppAuditResult> items = new ArrayList<>();

        void submit(List<AppAuditResult> values) {
            items.clear();
            items.addAll(values);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app_audit, parent, false);
            return new VH(view);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            AppAuditResult item = items.get(position);
            holder.appName.setText(item.appName);
            holder.packageName.setText(item.packageName);
            holder.methods.setText(android.text.TextUtils.join("\n", item.methods));
            holder.score.setText(getString(R.string.audit_score_fmt, item.score));

            holder.card.setCardBackgroundColor(themeConfig.cardColor);
            holder.appName.setTextColor(themeConfig.textPrimaryColor);
            holder.packageName.setTextColor(themeConfig.textSecondaryColor);
            holder.methods.setTextColor(themeConfig.textSecondaryColor);
            holder.score.setTextColor(themeConfig.accentColor);
            holder.card.setStrokeWidth(themeConfig.mode == ThemeConfig.MODE_MATERIAL_YOU ? 0 : 2);
            holder.card.setStrokeColor(themeConfig.strokeColor);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView appName;
            final TextView packageName;
            final TextView methods;
            final TextView score;

            VH(@NonNull View itemView) {
                super(itemView);
                card = (MaterialCardView) itemView;
                appName = itemView.findViewById(R.id.tvAuditAppName);
                packageName = itemView.findViewById(R.id.tvAuditPackage);
                methods = itemView.findViewById(R.id.tvAuditMethods);
                score = itemView.findViewById(R.id.tvAuditScore);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
