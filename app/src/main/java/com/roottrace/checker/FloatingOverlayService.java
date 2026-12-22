package com.roottrace.checker;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FloatingOverlayService extends Service {

    private WindowManager windowManager;
    private View overlayView;
    private WindowManager.LayoutParams params;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean minimized = false;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        ContextThemeWrapper themedContext = new ContextThemeWrapper(this, R.style.Theme_RootTraceChecker);
        overlayView = LayoutInflater.from(
                com.google.android.material.color.DynamicColors.wrapContextIfAvailable(themedContext)
        ).inflate(R.layout.overlay_popup, null);

        int layoutType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 60;
        params.y = 180;

        ThemeConfig cfg = ThemeConfig.load(themedContext);
        MaterialCardView card = overlayView.findViewById(R.id.overlayCard);
        TextView tvTitle = overlayView.findViewById(R.id.tvOverlayTitle);
        TextView tvStatus = overlayView.findViewById(R.id.tvOverlayStatus);
        TextView tvDetails = overlayView.findViewById(R.id.tvOverlayDetails);
        LinearLayout body = overlayView.findViewById(R.id.overlayBody);
        Button btnRoot = overlayView.findViewById(R.id.btnOverlayRoot);
        Button btnNoRoot = overlayView.findViewById(R.id.btnOverlayNoRoot);

        card.setCardBackgroundColor(cfg.cardColor);
        if (cfg.mode == ThemeConfig.MODE_MATERIAL_YOU) {
            card.setStrokeWidth(0);
        } else {
            card.setStrokeColor(cfg.accentColor);
            card.setStrokeWidth(3);
        }
        tvTitle.setTextColor(cfg.accentColor);
        tvStatus.setTextColor(cfg.textPrimaryColor);
        tvDetails.setTextColor(cfg.textSecondaryColor);
        btnRoot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(cfg.accentColor));
        btnRoot.setTextColor(Color.BLACK);
        btnNoRoot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(cfg.disclaimerBgColor));
        btnNoRoot.setTextColor(cfg.textPrimaryColor);

        overlayView.findViewById(R.id.btnOverlayClose).setOnClickListener(v -> stopSelf());
        overlayView.findViewById(R.id.btnOverlayMinimize).setOnClickListener(v -> {
            minimized = !minimized;
            body.setVisibility(minimized ? View.GONE : View.VISIBLE);
        });

        btnRoot.setOnClickListener(v -> runQuickScan(true, tvStatus, tvDetails, btnRoot, btnNoRoot));
        btnNoRoot.setOnClickListener(v -> runQuickScan(false, tvStatus, tvDetails, btnRoot, btnNoRoot));

        View header = overlayView.findViewById(R.id.overlayHeader);
        header.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = params.x;
                        initY = params.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = initX + (int) (event.getRawX() - touchX);
                        params.y = initY + (int) (event.getRawY() - touchY);
                        windowManager.updateViewLayout(overlayView, params);
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(overlayView, params);
    }

    private void runQuickScan(boolean requestRoot, TextView tvStatus, TextView tvDetails,
                              Button btnRoot, Button btnNoRoot) {
        btnRoot.setEnabled(false);
        btnNoRoot.setEnabled(false);
        tvStatus.setText(requestRoot ? R.string.status_scanning_root : R.string.status_scanning_traces);

        executor.execute(() -> {
            RootTraceInspector.Report report = RootTraceInspector.runAllChecks(getApplicationContext(), requestRoot);
            StringBuilder hits = new StringBuilder();
            for (TraceCheckResult r : report.results) {
                if (r.detected) {
                    if (hits.length() > 0) hits.append("\n");
                    hits.append("• ").append(r.title).append(" [").append(r.statusLabel).append("]");
                }
            }
            mainHandler.post(() -> {
                int pct = report.totalCount > 0 ? (report.detectedCount * 100) / report.totalCount : 0;
                tvStatus.setText(getString(R.string.trace_score_fmt, report.detectedCount, report.totalCount, pct));
                tvDetails.setText(hits.length() > 0 ? hits.toString() : getString(R.string.summary_clean));
                btnRoot.setEnabled(true);
                btnNoRoot.setEnabled(true);
            });
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (overlayView != null && windowManager != null) {
            windowManager.removeView(overlayView);
        }
        executor.shutdownNow();
    }
}
