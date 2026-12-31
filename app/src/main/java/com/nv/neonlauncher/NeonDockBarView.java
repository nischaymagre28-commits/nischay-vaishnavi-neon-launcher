package com.nv.neonlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.widget.LinearLayout;

/**
 * Pill-shaped bottom Dock Bar matching the photo, featuring:
 * - Animated rotating blue/violet/cyan neon glowing border
 * - Smooth switching between AMOLED obsidian pill and frosted Liquid Glass transparent pill
 */
public class NeonDockBarView extends LinearLayout {

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix sweepMatrix = new Matrix();

    private ThemeConfig theme = ThemeConfig.get(0);
    private boolean liquidGlass = false;
    private boolean lightEffects = true;
    private float phaseDeg = 0f;

    public NeonDockBarView(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setWillNotDraw(false);
        ringPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStyle(Paint.Style.STROKE);
    }

    public void updateStyle(ThemeConfig theme, boolean liquidGlass, boolean lightEffects) {
        this.theme = theme != null ? theme : ThemeConfig.get(0);
        this.liquidGlass = liquidGlass;
        this.lightEffects = lightEffects;
        invalidate();
    }

    public void setSharedPhase(float phaseDeg) {
        this.phaseDeg = phaseDeg;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            super.onDraw(canvas);
            return;
        }
        float pad = dp(8);
        rect.set(pad, pad, w - pad, h - pad);
        float cr = rect.height() / 2f;

        int c1 = theme.getDynamicPrimary(phaseDeg);
        int c2 = theme.getDynamicSecondary(phaseDeg);
        int c3 = theme.getDynamicAccent(phaseDeg);

        SweepGradient sweep = new SweepGradient(
            w / 2f, h / 2f,
            new int[]{c1, c2, c3, c1},
            new float[]{0f, 0.35f, 0.70f, 1f}
        );
        sweepMatrix.setRotate(phaseDeg, w / 2f, h / 2f);
        sweep.setLocalMatrix(sweepMatrix);

        // Soft neon outer aura glow around the pill dock
        if (lightEffects) {
            glowPaint.setShader(sweep);
            glowPaint.setStrokeWidth(dp(12));
            glowPaint.setAlpha(68);
            canvas.drawRoundRect(rect, cr, cr, glowPaint);

            glowPaint.setStrokeWidth(dp(6));
            glowPaint.setAlpha(125);
            canvas.drawRoundRect(rect, cr, cr, glowPaint);
        }

        // Fill: deep obsidian pill OR frosted transparent Liquid Glass pill
        if (liquidGlass) {
            LinearGradient glassFill = new LinearGradient(
                0, rect.top, 0, rect.bottom,
                new int[]{Color.argb(95, 255, 255, 255), Color.argb(42, Color.red(c1), Color.green(c1), Color.blue(c1)), Color.argb(62, 12, 15, 28)},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
            );
            fillPaint.setShader(glassFill);
        } else {
            fillPaint.setShader(null);
            fillPaint.setColor(Color.parseColor("#E60D0F14"));
        }
        canvas.drawRoundRect(rect, cr, cr, fillPaint);

        // Crisp glowing neon border ring
        ringPaint.setShader(sweep);
        ringPaint.setStrokeWidth(dp(2.6f));
        ringPaint.setAlpha(lightEffects ? 255 : 165);
        canvas.drawRoundRect(rect, cr, cr, ringPaint);

        if (liquidGlass) {
            rimPaint.setColor(Color.argb(120, 255, 255, 255));
            rimPaint.setStrokeWidth(dp(1.0f));
            RectF inner = new RectF(rect.left + dp(2), rect.top + dp(2), rect.right - dp(2), rect.bottom - dp(2));
            canvas.drawRoundRect(inner, cr - dp(2), cr - dp(2), rimPaint);
        }

        super.onDraw(canvas);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
