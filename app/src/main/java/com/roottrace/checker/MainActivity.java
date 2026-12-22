package com.roottrace.checker;

import android.os.Build;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private TextView tvSummaryStatus;
    private TextView tvTraceScore;
    private TextView tvDeviceInfo;
    private ProgressBar progressTraces;
    private MaterialButton btnCheckWithRoot;
    private MaterialButton btnCheckNoRoot;
    private TraceAdapter adapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvSummaryStatus = findViewById(R.id.tvSummaryStatus);
        tvTraceScore = findViewById(R.id.tvTraceScore);
        tvDeviceInfo = findViewById(R.id.tvDeviceInfo);
        progressTraces = findViewById(R.id.progressTraces);
        btnCheckWithRoot = findViewById(R.id.btnCheckWithRoot);
        btnCheckNoRoot = findViewById(R.id.btnCheckNoRoot);

        RecyclerView rvResults = findViewById(R.id.rvResults);
        rvResults.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TraceAdapter();
        rvResults.setAdapter(adapter);

        String deviceSummary = Build.MANUFACTURER + " " + Build.MODEL
                + " • Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")";
        tvDeviceInfo.setText(deviceSummary);

        findViewById(R.id.btnDisclaimer).setOnClickListener(v -> showDisclaimerDialog());
        btnCheckWithRoot.setOnClickListener(v -> runDiagnostics(true));
        btnCheckNoRoot.setOnClickListener(v -> runDiagnostics(false));
    }

    private void showDisclaimerDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Дисклеймер (Read-Only)")
                .setMessage(R.string.disclaimer_full)
                .setPositiveButton("Понятно", null)
                .show();
    }

    private void runDiagnostics(boolean requestRoot) {
        btnCheckWithRoot.setEnabled(false);
        btnCheckNoRoot.setEnabled(false);
        tvSummaryStatus.setText(requestRoot ? "Запрос Root и сканирование..." : "Сканирование следов...");
        tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_blue));

        executor.execute(() -> {
            RootTraceInspector.Report report = RootTraceInspector.runAllChecks(getApplicationContext(), requestRoot);
            runOnUiThread(() -> {
                adapter.submitList(report.results);
                updateSummary(report);
                btnCheckWithRoot.setEnabled(true);
                btnCheckNoRoot.setEnabled(true);
            });
        });
    }

    private void updateSummary(RootTraceInspector.Report report) {
        int pct = report.totalCount > 0 ? (report.detectedCount * 100) / report.totalCount : 0;
        progressTraces.setProgress(pct);
        tvTraceScore.setText("Обнаружено индикаторов: " + report.detectedCount + " из " + report.totalCount
                + " (" + pct + "%)");

        if (report.rootGranted) {
            tvSummaryStatus.setText("Активный Root-доступ подтверждён");
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
        } else if (report.detectedCount == 0) {
            tvSummaryStatus.setText("Чисто — следов Root не обнаружено");
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green));
        } else if (report.detectedCount <= 2) {
            tvSummaryStatus.setText("Обнаружены минимальные следы");
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_yellow));
        } else {
            tvSummaryStatus.setText("Обнаружены множественные следы Root / Temp-Root");
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
