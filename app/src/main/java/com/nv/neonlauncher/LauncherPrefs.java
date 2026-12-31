package com.nv.neonlauncher;

import android.content.Context;
import android.content.SharedPreferences;

public class LauncherPrefs {
    private static final String PREF_NAME = "nv_launcher_prefs";

    private static final String KEY_LIQUID_GLASS = "liquid_glass_on";
    private static final String KEY_THEME_ID = "theme_id";
    private static final String KEY_ICON_STYLE = "icon_style";
    private static final String KEY_LIGHT_EFFECTS = "light_effects_on";
    private static final String KEY_SHOW_LABELS = "show_labels";
    private static final String KEY_ANIM_MODE = "anim_mode"; // 0=Auto, 1=Ultra, 2=Balanced, 3=LowRAM

    public static final int ICON_STYLE_OBSIDIAN_MONO = 0; // Photo match glossy dark silver mono
    public static final int ICON_STYLE_NEON_OUTLINE = 1;  // Glowing neon-tinted glyph on obsidian
    public static final int ICON_STYLE_ORIGINAL_GLOSS = 2;// Original colorful icon in glowing orb
    public static final int ICON_STYLE_LIQUID_CRYSTAL = 3;// Frosted transparent crystal orb

    private final SharedPreferences prefs;

    public LauncherPrefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean isLiquidGlass() {
        return prefs.getBoolean(KEY_LIQUID_GLASS, false);
    }

    public void setLiquidGlass(boolean enabled) {
        prefs.edit().putBoolean(KEY_LIQUID_GLASS, enabled).apply();
    }

    public int getThemeId() {
        return prefs.getInt(KEY_THEME_ID, 0);
    }

    public void setThemeId(int themeId) {
        prefs.edit().putInt(KEY_THEME_ID, themeId).apply();
    }

    public int getIconStyle() {
        return prefs.getInt(KEY_ICON_STYLE, ICON_STYLE_ORIGINAL_GLOSS);
    }

    public void setIconStyle(int style) {
        prefs.edit().putInt(KEY_ICON_STYLE, style).apply();
    }

    public boolean isLightEffectsEnabled() {
        return prefs.getBoolean(KEY_LIGHT_EFFECTS, true);
    }

    public void setLightEffectsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_LIGHT_EFFECTS, enabled).apply();
    }

    public boolean isShowLabels() {
        return prefs.getBoolean(KEY_SHOW_LABELS, false);
    }

    public void setShowLabels(boolean enabled) {
        prefs.edit().putBoolean(KEY_SHOW_LABELS, enabled).apply();
    }

    public int getAnimMode() {
        return prefs.getInt(KEY_ANIM_MODE, 0);
    }

    public void setAnimMode(int mode) {
        prefs.edit().putInt(KEY_ANIM_MODE, mode).apply();
    }

    /** Returns effective particle count tuned for RAM tier & user preference. */
    public int getEffectiveParticleCount() {
        int mode = getAnimMode();
        if (mode == 1) return 46;
        if (mode == 2) return 26;
        if (mode == 3) return 12;
        NVApplication app = NVApplication.getInstance();
        int tier = app != null ? app.getRamTier() : 2;
        if (tier == 1) return 14;
        if (tier == 2) return 28;
        return 42;
    }

    public long getFrameIntervalMs() {
        int mode = getAnimMode();
        if (mode == 3) return 32L; // ~30fps battery/RAM saver
        NVApplication app = NVApplication.getInstance();
        if (mode == 0 && app != null && app.getRamTier() == 1) return 28L;
        return 16L; // Silky 60fps
    }
}
