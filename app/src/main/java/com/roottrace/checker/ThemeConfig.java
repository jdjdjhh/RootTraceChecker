package com.roottrace.checker;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

public class ThemeConfig {

    public static final int MODE_CLASSIC = 0;
    public static final int MODE_NEON = 1;
    public static final int MODE_CUSTOM = 2;

    public static final int LAYOUT_ROW = 0;
    public static final int LAYOUT_STACKED = 1;

    private static final String PREFS = "root_trace_theme_prefs";
    private static final String KEY_MODE = "mode";
    private static final String KEY_ACCENT = "custom_accent";
    private static final String KEY_BG = "custom_bg";
    private static final String KEY_CARD = "custom_card";
    private static final String KEY_RADIUS_DP = "custom_radius_dp";
    private static final String KEY_LAYOUT = "custom_layout";

    public int mode;
    public int accentColor;
    public int secondaryAccentColor;
    public int bgColor;
    public int cardColor;
    public int strokeColor;
    public int disclaimerBgColor;
    public int buttonRadiusDp;
    public int buttonLayout;

    public static ThemeConfig load(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ThemeConfig cfg = new ThemeConfig();
        cfg.mode = sp.getInt(KEY_MODE, MODE_CLASSIC);
        cfg.accentColor = sp.getInt(KEY_ACCENT, Color.parseColor("#38BDF8"));
        cfg.bgColor = sp.getInt(KEY_BG, Color.parseColor("#0F172A"));
        cfg.cardColor = sp.getInt(KEY_CARD, Color.parseColor("#1E293B"));
        cfg.buttonRadiusDp = sp.getInt(KEY_RADIUS_DP, 12);
        cfg.buttonLayout = sp.getInt(KEY_LAYOUT, LAYOUT_ROW);
        cfg.applyPresetDefaultsIfNeeded();
        return cfg;
    }

    public void save(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_MODE, mode)
                .putInt(KEY_ACCENT, accentColor)
                .putInt(KEY_BG, bgColor)
                .putInt(KEY_CARD, cardColor)
                .putInt(KEY_RADIUS_DP, buttonRadiusDp)
                .putInt(KEY_LAYOUT, buttonLayout)
                .apply();
    }

    public void applyPresetDefaultsIfNeeded() {
        if (mode == MODE_CLASSIC) {
            bgColor = Color.parseColor("#0F172A");
            cardColor = Color.parseColor("#1E293B");
            accentColor = Color.parseColor("#38BDF8");
            secondaryAccentColor = Color.parseColor("#38BDF8");
            strokeColor = Color.parseColor("#334155");
            disclaimerBgColor = Color.parseColor("#172554");
            buttonRadiusDp = 12;
            buttonLayout = LAYOUT_ROW;
        } else if (mode == MODE_NEON) {
            bgColor = Color.parseColor("#060714");
            cardColor = Color.parseColor("#11132B");
            accentColor = Color.parseColor("#00F5D4");
            secondaryAccentColor = Color.parseColor("#FF2A85");
            strokeColor = Color.parseColor("#00F5D4");
            disclaimerBgColor = Color.parseColor("#1B0F2E");
            buttonRadiusDp = 24;
            buttonLayout = LAYOUT_STACKED;
        } else {
            secondaryAccentColor = accentColor;
            strokeColor = accentColor;
            disclaimerBgColor = blendColor(cardColor, accentColor, 0.18f);
        }
    }

    private static int blendColor(int base, int overlay, float ratio) {
        int r = (int) (Color.red(base) * (1 - ratio) + Color.red(overlay) * ratio);
        int g = (int) (Color.green(base) * (1 - ratio) + Color.green(overlay) * ratio);
        int b = (int) (Color.blue(base) * (1 - ratio) + Color.blue(overlay) * ratio);
        return Color.rgb(r, g, b);
    }
}
