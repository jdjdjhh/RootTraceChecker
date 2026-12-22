package com.roottrace.checker;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import com.google.android.material.color.MaterialColors;

public class ThemeConfig {

    public static final int MODE_MATERIAL_YOU = 0;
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
    private static final String KEY_DEFAULT_M3_V1211 = "default_m3_v1211";

    public int mode;
    public int accentColor;
    public int secondaryAccentColor;
    public int bgColor;
    public int cardColor;
    public int strokeColor;
    public int disclaimerBgColor;
    public int textPrimaryColor;
    public int textSecondaryColor;
    public int buttonRadiusDp;
    public int buttonLayout;

    public static ThemeConfig load(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ThemeConfig cfg = new ThemeConfig();
        if (!sp.getBoolean(KEY_DEFAULT_M3_V1211, false)) {
            sp.edit()
                    .putInt(KEY_MODE, MODE_MATERIAL_YOU)
                    .putBoolean(KEY_DEFAULT_M3_V1211, true)
                    .apply();
        }
        cfg.mode = sp.getInt(KEY_MODE, MODE_MATERIAL_YOU);
        cfg.accentColor = sp.getInt(KEY_ACCENT, Color.parseColor("#A8C7FA"));
        cfg.bgColor = sp.getInt(KEY_BG, Color.parseColor("#111318"));
        cfg.cardColor = sp.getInt(KEY_CARD, Color.parseColor("#1D2026"));
        cfg.buttonRadiusDp = sp.getInt(KEY_RADIUS_DP, 28);
        cfg.buttonLayout = sp.getInt(KEY_LAYOUT, LAYOUT_ROW);
        cfg.applyPresetDefaultsIfNeeded(context);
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

    public void applyPresetDefaultsIfNeeded(Context context) {
        if (mode == MODE_MATERIAL_YOU) {
            bgColor = MaterialColors.getColor(context, android.R.attr.colorBackground, Color.parseColor("#111318"));
            cardColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSurfaceContainer, Color.parseColor("#1D2026"));
            accentColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#A8C7FA"));
            secondaryAccentColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorSecondary, Color.parseColor("#BCC7DC"));
            disclaimerBgColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimaryContainer, Color.parseColor("#283041"));
            strokeColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOutlineVariant, Color.parseColor("#44474F"));
            textPrimaryColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, Color.parseColor("#E2E2E9"));
            textSecondaryColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, Color.parseColor("#C4C6D0"));
            buttonRadiusDp = 28;
            buttonLayout = LAYOUT_ROW;
        } else if (mode == MODE_NEON) {
            bgColor = Color.parseColor("#060714");
            cardColor = Color.parseColor("#11132B");
            accentColor = Color.parseColor("#00F5D4");
            secondaryAccentColor = Color.parseColor("#FF2A85");
            strokeColor = Color.parseColor("#00F5D4");
            disclaimerBgColor = Color.parseColor("#1B0F2E");
            textPrimaryColor = Color.parseColor("#F8FAFC");
            textSecondaryColor = Color.parseColor("#94A3B8");
            buttonRadiusDp = 24;
            buttonLayout = LAYOUT_STACKED;
        } else {
            secondaryAccentColor = accentColor;
            strokeColor = blendColor(cardColor, accentColor, 0.35f);
            disclaimerBgColor = blendColor(cardColor, accentColor, 0.22f);
            textPrimaryColor = Color.parseColor("#F8FAFC");
            textSecondaryColor = Color.parseColor("#94A3B8");
        }
    }

    private static int blendColor(int base, int overlay, float ratio) {
        int r = (int) (Color.red(base) * (1 - ratio) + Color.red(overlay) * ratio);
        int g = (int) (Color.green(base) * (1 - ratio) + Color.green(overlay) * ratio);
        int b = (int) (Color.blue(base) * (1 - ratio) + Color.blue(overlay) * ratio);
        return Color.rgb(r, g, b);
    }
}
