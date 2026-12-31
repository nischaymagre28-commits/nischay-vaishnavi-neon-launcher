package com.nv.neonlauncher;

import android.graphics.Color;

public class ThemeConfig {
    public final int id;
    public final String name;
    public final int primaryGlow;
    public final int secondaryGlow;
    public final int accentGlow;
    public final int badgeGlow;
    public final int glassTint;
    public final int iconTint;
    public final boolean rgbCycle;

    public ThemeConfig(int id, String name, int primaryGlow, int secondaryGlow,
                       int accentGlow, int badgeGlow, int glassTint, int iconTint, boolean rgbCycle) {
        this.id = id;
        this.name = name;
        this.primaryGlow = primaryGlow;
        this.secondaryGlow = secondaryGlow;
        this.accentGlow = accentGlow;
        this.badgeGlow = badgeGlow;
        this.glassTint = glassTint;
        this.iconTint = iconTint;
        this.rgbCycle = rgbCycle;
    }

    public static final ThemeConfig[] THEMES = new ThemeConfig[]{
        new ThemeConfig(
            0, "Royal Blue (Photo Match)",
            Color.parseColor("#3B5BFF"),
            Color.parseColor("#7B2FFF"),
            Color.parseColor("#00D4FF"),
            Color.parseColor("#FF2E55"),
            Color.parseColor("#380B122E"),
            Color.parseColor("#D8E2FF"),
            false
        ),
        new ThemeConfig(
            1, "Cyber Crimson",
            Color.parseColor("#FF2452"),
            Color.parseColor("#B012FF"),
            Color.parseColor("#FF6B8A"),
            Color.parseColor("#FF2452"),
            Color.parseColor("#38240612"),
            Color.parseColor("#FFD9E2"),
            false
        ),
        new ThemeConfig(
            2, "Emerald Pulse",
            Color.parseColor("#00E676"),
            Color.parseColor("#00B8D4"),
            Color.parseColor("#69F0AE"),
            Color.parseColor("#FF2E55"),
            Color.parseColor("#38041C16"),
            Color.parseColor("#D8FFF0"),
            false
        ),
        new ThemeConfig(
            3, "Golden Royale",
            Color.parseColor("#FFB300"),
            Color.parseColor("#FF6D00"),
            Color.parseColor("#FFE082"),
            Color.parseColor("#FF2E55"),
            Color.parseColor("#381F1504"),
            Color.parseColor("#FFF4D4"),
            false
        ),
        new ThemeConfig(
            4, "RGB Aurora (Live)",
            Color.parseColor("#00E5FF"),
            Color.parseColor("#D500F9"),
            Color.parseColor("#FF1744"),
            Color.parseColor("#FF2E55"),
            Color.parseColor("#380C0E22"),
            Color.parseColor("#FFFFFF"),
            true
        )
    };

    public static ThemeConfig get(int id) {
        if (id < 0 || id >= THEMES.length) return THEMES[0];
        return THEMES[id];
    }

    public int getDynamicPrimary(float phaseDeg) {
        if (!rgbCycle) return primaryGlow;
        return Color.HSVToColor(new float[]{(phaseDeg % 360f + 360f) % 360f, 0.90f, 1.0f});
    }

    public int getDynamicSecondary(float phaseDeg) {
        if (!rgbCycle) return secondaryGlow;
        return Color.HSVToColor(new float[]{((phaseDeg + 110f) % 360f + 360f) % 360f, 0.92f, 1.0f});
    }

    public int getDynamicAccent(float phaseDeg) {
        if (!rgbCycle) return accentGlow;
        return Color.HSVToColor(new float[]{((phaseDeg + 210f) % 360f + 360f) % 360f, 0.85f, 1.0f});
    }
}
