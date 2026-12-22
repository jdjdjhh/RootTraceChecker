package com.roottrace.checker;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private LinearLayout rootContainer;
    private MaterialCardView cardDisclaimer;
    private MaterialCardView cardSummary;
    private LinearLayout actionButtonsContainer;
    private TextView tvVersionBadge;
    private TextView tvSummaryStatus;
    private TextView tvTraceScore;
    private TextView tvDeviceInfo;
    private ProgressBar progressTraces;
    private MaterialButton btnExplorer;
    private MaterialButton btnPopup;
    private MaterialButton btnTheme;
    private MaterialButton btnCheckWithRoot;
    private MaterialButton btnCheckNoRoot;
    private TraceAdapter adapter;
    private ThemeConfig themeConfig;
    private RootTraceInspector.Report lastReport;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private static final int[] ACCENT_SWATCHES = {
            Color.parseColor("#38BDF8"),
            Color.parseColor("#00F5D4"),
            Color.parseColor("#FF2A85"),
            Color.parseColor("#A855F7"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#22C55E")
    };

    private static final int[] BG_SWATCHES = {
            Color.parseColor("#0F172A"),
            Color.parseColor("#060714"),
            Color.parseColor("#000000"),
            Color.parseColor("#18181B")
    };

    private static final int[] CARD_SWATCHES = {
            Color.parseColor("#1E293B"),
            Color.parseColor("#11132B"),
            Color.parseColor("#141414"),
            Color.parseColor("#27272A")
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        rootContainer = findViewById(R.id.rootContainer);
        cardDisclaimer = findViewById(R.id.cardDisclaimer);
        cardSummary = findViewById(R.id.cardSummary);
        actionButtonsContainer = findViewById(R.id.actionButtonsContainer);
        tvVersionBadge = findViewById(R.id.tvVersionBadge);
        tvSummaryStatus = findViewById(R.id.tvSummaryStatus);
        tvTraceScore = findViewById(R.id.tvTraceScore);
        tvDeviceInfo = findViewById(R.id.tvDeviceInfo);
        progressTraces = findViewById(R.id.progressTraces);
        btnExplorer = findViewById(R.id.btnExplorer);
        btnPopup = findViewById(R.id.btnPopup);
        btnTheme = findViewById(R.id.btnTheme);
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

        themeConfig = ThemeConfig.load(this);
        applyTheme(themeConfig);

        findViewById(R.id.btnDisclaimer).setOnClickListener(v -> showDisclaimerDialog());
        btnExplorer.setOnClickListener(v -> startActivity(new Intent(this, ExplorerActivity.class)));
        btnPopup.setOnClickListener(v -> launchPopupMode());
        btnTheme.setOnClickListener(v -> showThemeCustomizerDialog());
        btnCheckWithRoot.setOnClickListener(v -> runDiagnostics(true));
        btnCheckNoRoot.setOnClickListener(v -> runDiagnostics(false));
    }

    private void launchPopupMode() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.overlay_permission_needed, Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return;
        }
        startService(new Intent(this, FloatingOverlayService.class));
    }

    private void applyTheme(ThemeConfig cfg) {
        cfg.applyPresetDefaultsIfNeeded();
        rootContainer.setBackgroundColor(cfg.bgColor);

        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(cfg.bgColor);
            window.setNavigationBarColor(cfg.bgColor);
        }

        tvVersionBadge.setTextColor(cfg.accentColor);
        btnExplorer.setTextColor(cfg.accentColor);
        btnExplorer.setStrokeColor(ColorStateList.valueOf(cfg.accentColor));
        btnPopup.setTextColor(cfg.accentColor);
        btnPopup.setStrokeColor(ColorStateList.valueOf(cfg.accentColor));
        btnTheme.setTextColor(cfg.accentColor);
        btnTheme.setStrokeColor(ColorStateList.valueOf(cfg.accentColor));

        cardDisclaimer.setCardBackgroundColor(cfg.disclaimerBgColor);
        cardDisclaimer.setStrokeColor(cfg.accentColor);

        cardSummary.setCardBackgroundColor(cfg.cardColor);
        cardSummary.setStrokeColor(cfg.strokeColor);
        cardSummary.setStrokeWidth(cfg.mode == ThemeConfig.MODE_NEON ? dp(2) : dp(1));

        progressTraces.setProgressTintList(ColorStateList.valueOf(cfg.accentColor));

        int radiusPx = dp(cfg.buttonRadiusDp);
        btnCheckWithRoot.setCornerRadius(radiusPx);
        btnCheckNoRoot.setCornerRadius(radiusPx);

        btnCheckWithRoot.setBackgroundTintList(ColorStateList.valueOf(cfg.accentColor));
        btnCheckWithRoot.setTextColor(isColorLight(cfg.accentColor) ? Color.BLACK : Color.WHITE);

        int secondaryColor = cfg.mode == ThemeConfig.MODE_NEON ? cfg.secondaryAccentColor : cfg.accentColor;
        btnCheckNoRoot.setTextColor(secondaryColor);
        btnCheckNoRoot.setStrokeColor(ColorStateList.valueOf(secondaryColor));
        btnCheckNoRoot.setStrokeWidth(cfg.mode == ThemeConfig.MODE_NEON ? dp(2) : dp(1));

        if (cfg.buttonLayout == ThemeConfig.LAYOUT_STACKED) {
            actionButtonsContainer.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
            p1.setMargins(0, 0, 0, dp(8));
            btnCheckWithRoot.setLayoutParams(p1);

            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
            p2.setMargins(0, 0, 0, 0);
            btnCheckNoRoot.setLayoutParams(p2);
        } else {
            actionButtonsContainer.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                    0, dp(48), 1f);
            p1.setMargins(0, 0, dp(6), 0);
            btnCheckWithRoot.setLayoutParams(p1);

            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    0, dp(48), 1f);
            p2.setMargins(dp(6), 0, 0, 0);
            btnCheckNoRoot.setLayoutParams(p2);
        }

        adapter.setThemeConfig(cfg);
    }

    private void showThemeCustomizerDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_theme_customizer, null);

        MaterialButton btnClassic = view.findViewById(R.id.btnPresetClassic);
        MaterialButton btnNeon = view.findViewById(R.id.btnPresetNeon);
        MaterialButton btnCustom = view.findViewById(R.id.btnPresetCustom);
        LinearLayout customPanel = view.findViewById(R.id.customOptionsPanel);

        LinearLayout rowAccent = view.findViewById(R.id.rowAccentSwatches);
        LinearLayout rowBg = view.findViewById(R.id.rowBgSwatches);
        LinearLayout rowCard = view.findViewById(R.id.rowCardSwatches);

        MaterialButton btnSharp = view.findViewById(R.id.btnRadiusSharp);
        MaterialButton btnRounded = view.findViewById(R.id.btnRadiusRounded);
        MaterialButton btnPill = view.findViewById(R.id.btnRadiusPill);

        MaterialButton btnRow = view.findViewById(R.id.btnLayoutRow);
        MaterialButton btnStacked = view.findViewById(R.id.btnLayoutStacked);

        final ThemeConfig draft = ThemeConfig.load(this);

        Runnable refreshDialogState = () -> {
            styleToggle(btnClassic, draft.mode == ThemeConfig.MODE_CLASSIC, draft.accentColor);
            styleToggle(btnNeon, draft.mode == ThemeConfig.MODE_NEON, draft.accentColor);
            styleToggle(btnCustom, draft.mode == ThemeConfig.MODE_CUSTOM, draft.accentColor);

            customPanel.setAlpha(draft.mode == ThemeConfig.MODE_CUSTOM ? 1f : 0.45f);
            styleToggle(btnSharp, draft.buttonRadiusDp == 4, draft.accentColor);
            styleToggle(btnRounded, draft.buttonRadiusDp == 12, draft.accentColor);
            styleToggle(btnPill, draft.buttonRadiusDp == 28, draft.accentColor);

            styleToggle(btnRow, draft.buttonLayout == ThemeConfig.LAYOUT_ROW, draft.accentColor);
            styleToggle(btnStacked, draft.buttonLayout == ThemeConfig.LAYOUT_STACKED, draft.accentColor);
        };

        populateSwatches(rowAccent, ACCENT_SWATCHES, color -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.accentColor = color;
            refreshDialogState.run();
        });
        populateSwatches(rowBg, BG_SWATCHES, color -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.bgColor = color;
            refreshDialogState.run();
        });
        populateSwatches(rowCard, CARD_SWATCHES, color -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.cardColor = color;
            refreshDialogState.run();
        });

        btnClassic.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CLASSIC;
            draft.applyPresetDefaultsIfNeeded();
            refreshDialogState.run();
        });
        btnNeon.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_NEON;
            draft.applyPresetDefaultsIfNeeded();
            refreshDialogState.run();
        });
        btnCustom.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.applyPresetDefaultsIfNeeded();
            refreshDialogState.run();
        });

        btnSharp.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.buttonRadiusDp = 4;
            refreshDialogState.run();
        });
        btnRounded.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.buttonRadiusDp = 12;
            refreshDialogState.run();
        });
        btnPill.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.buttonRadiusDp = 28;
            refreshDialogState.run();
        });

        btnRow.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.buttonLayout = ThemeConfig.LAYOUT_ROW;
            refreshDialogState.run();
        });
        btnStacked.setOnClickListener(v -> {
            draft.mode = ThemeConfig.MODE_CUSTOM;
            draft.buttonLayout = ThemeConfig.LAYOUT_STACKED;
            refreshDialogState.run();
        });

        refreshDialogState.run();

        new AlertDialog.Builder(this)
                .setTitle(R.string.theme_dialog_title)
                .setView(view)
                .setPositiveButton(R.string.theme_apply, (d, w) -> {
                    themeConfig = draft;
                    themeConfig.save(this);
                    applyTheme(themeConfig);
                })
                .setNeutralButton(R.string.theme_reset, (d, w) -> {
                    draft.mode = ThemeConfig.MODE_CLASSIC;
                    draft.applyPresetDefaultsIfNeeded();
                    themeConfig = draft;
                    themeConfig.save(this);
                    applyTheme(themeConfig);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private interface OnColorPick {
        void onPick(int color);
    }

    private void populateSwatches(LinearLayout container, int[] colors, OnColorPick listener) {
        container.removeAllViews();
        for (int c : colors) {
            View swatch = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
            lp.setMargins(0, 0, dp(10), 0);
            swatch.setLayoutParams(lp);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(c);
            bg.setStroke(dp(2), Color.parseColor("#64748B"));
            swatch.setBackground(bg);
            swatch.setOnClickListener(v -> listener.onPick(c));
            container.addView(swatch);
        }
    }

    private void styleToggle(MaterialButton btn, boolean selected, int accent) {
        if (selected) {
            btn.setBackgroundTintList(ColorStateList.valueOf(accent));
            btn.setTextColor(isColorLight(accent) ? Color.BLACK : Color.WHITE);
            btn.setStrokeWidth(0);
        } else {
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            btn.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            btn.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.divider)));
            btn.setStrokeWidth(dp(1));
        }
    }

    private void showDisclaimerDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.disclaimer_title)
                .setMessage(R.string.disclaimer_full)
                .setPositiveButton(R.string.disclaimer_ok, null)
                .show();
    }

    private void runDiagnostics(boolean requestRoot) {
        btnCheckWithRoot.setEnabled(false);
        btnCheckNoRoot.setEnabled(false);
        tvSummaryStatus.setText(requestRoot ? R.string.status_scanning_root : R.string.status_scanning_traces);
        tvSummaryStatus.setTextColor(themeConfig.accentColor);

        executor.execute(() -> {
            RootTraceInspector.Report report = RootTraceInspector.runAllChecks(getApplicationContext(), requestRoot);
            runOnUiThread(() -> {
                lastReport = report;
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
        tvTraceScore.setText(getString(R.string.trace_score_fmt, report.detectedCount, report.totalCount, pct));

        if (report.rootGranted) {
            tvSummaryStatus.setText(R.string.summary_root_granted);
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
        } else if (report.detectedCount == 0) {
            tvSummaryStatus.setText(R.string.summary_clean);
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_green));
        } else if (report.detectedCount <= 2) {
            tvSummaryStatus.setText(R.string.summary_minimal);
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_yellow));
        } else {
            tvSummaryStatus.setText(R.string.summary_multiple);
            tvSummaryStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
        }
    }

    private int dp(int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }

    private static boolean isColorLight(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return luminance > 0.6;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
