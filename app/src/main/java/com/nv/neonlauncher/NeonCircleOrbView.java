package com.nv.neonlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

/**
 * Glossy 3D circular app icon orb matching the exact photo look, with:
 * - Animated rotating blue/violet neon glowing halo ring around EVERY app icon
 * - Liquid Glass Transparent orb mode with crisp specular crystal rim
 * - Smooth spring press animation on tap
 * - Optional compact label beneath
 */
public class NeonCircleOrbView extends View {

    private final Paint glowOuterPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specularPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint drawerDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix sweepMatrix = new Matrix();

    private AppItem appItem;
    private Bitmap iconBitmap;
    private ThemeConfig theme = ThemeConfig.get(0);
    private boolean liquidGlass = false;
    private boolean lightEffects = true;
    private boolean showLabel = false;
    private boolean strongGlow = true;
    private float angleOffset = 0f;
    private int lastSize = -1;
    private SweepGradient cachedSweep;
    private int cachedPrimary = 0, cachedSecondary = 0, cachedAccent = 0;
    private long startMs = SystemClock.uptimeMillis();
    private boolean animateSelf = false;

    private final Runnable pulseTick = new Runnable() {
        @Override
        public void run() {
            if (!animateSelf) return;
            invalidate();
            postDelayed(this, 32L);
        }
    };

    public NeonCircleOrbView(Context context) {
        super(context);
        ringPaint.setStyle(Paint.Style.STROKE);
        glowOuterPaint.setStyle(Paint.Style.STROKE);
        glassRimPaint.setStyle(Paint.Style.STROKE);
        labelPaint.setColor(Color.parseColor("#DDE4FF"));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setShadowLayer(4f, 0f, 1f, Color.BLACK);
        setWillNotDraw(false);
    }

    public void bind(AppItem item, Bitmap icon, ThemeConfig theme, boolean liquidGlass,
                     boolean lightEffects, boolean showLabel, boolean strongGlow, float angleOffset) {
        this.appItem = item;
        this.iconBitmap = icon;
        this.theme = theme != null ? theme : ThemeConfig.get(0);
        this.liquidGlass = liquidGlass;
        this.lightEffects = lightEffects;
        this.showLabel = showLabel;
        this.strongGlow = strongGlow;
        this.angleOffset = angleOffset;
        invalidate();
    }

    public void setSharedPhase(float phaseDeg) {
        this.angleOffset = phaseDeg;
        invalidate();
    }

    public void setAnimateSelf(boolean enabled) {
        if (this.animateSelf == enabled) return;
        this.animateSelf = enabled;
        removeCallbacks(pulseTick);
        if (enabled) post(pulseTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(pulseTick);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            animate().scaleX(0.88f).scaleY(0.88f).setDuration(90).start();
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            animate().scaleX(1.0f).scaleY(1.0f).setDuration(190).start();
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float t = (SystemClock.uptimeMillis() - startMs) / 1000f;
        float dynAngle = angleOffset + (animateSelf ? t * 65f : 0f);
        float pulse = 0.80f + 0.20f * (float) Math.sin((t * 2.8f) + angleOffset * 0.05f);

        float labelSpace = showLabel ? (h * 0.20f) : 0f;
        float orbArea = Math.min(w, h - labelSpace);
        float cx = w / 2f;
        float cy = (h - labelSpace) / 2f;
        float radius = orbArea * 0.38f;

        int c1 = theme.getDynamicPrimary(dynAngle);
        int c2 = theme.getDynamicSecondary(dynAngle);
        int c3 = theme.getDynamicAccent(dynAngle);

        // 1. Multi-layer animated neon glowing outer halo ring (EXACT photo blue glow style!)
        if (lightEffects) {
            float glowWidth = radius * (strongGlow ? 0.36f : 0.22f) * pulse;
            RadialGradient halo = new RadialGradient(
                cx, cy, radius + glowWidth,
                new int[]{
                    Color.argb(strongGlow ? 175 : 115, Color.red(c1), Color.green(c1), Color.blue(c1)),
                    Color.argb(strongGlow ? 92 : 52, Color.red(c2), Color.green(c2), Color.blue(c2)),
                    Color.argb(0, Color.red(c1), Color.green(c1), Color.blue(c1))
                },
                new float[]{0.60f, 0.82f, 1.0f},
                Shader.TileMode.CLAMP
            );
            glowOuterPaint.setStyle(Paint.Style.FILL);
            glowOuterPaint.setShader(halo);
            canvas.drawCircle(cx, cy, radius + glowWidth, glowOuterPaint);
        }

        // 2. Orb body: Glossy obsidian sphere (default) OR Liquid Glass translucent crystal orb
        if (liquidGlass) {
            LinearGradient glassFill = new LinearGradient(
                cx - radius, cy - radius, cx + radius, cy + radius,
                new int[]{
                    Color.argb(95, 255, 255, 255),
                    Color.argb(46, Color.red(c1), Color.green(c1), Color.blue(c1)),
                    Color.argb(30, 12, 16, 36),
                    Color.argb(72, 255, 255, 255)
                },
                new float[]{0f, 0.35f, 0.72f, 1f},
                Shader.TileMode.CLAMP
            );
            bodyPaint.setShader(glassFill);
            canvas.drawCircle(cx, cy, radius, bodyPaint);
        } else {
            RadialGradient obsFill = new RadialGradient(
                cx - radius * 0.20f, cy - radius * 0.28f, radius * 1.25f,
                new int[]{
                    Color.parseColor("#2A2D36"),
                    Color.parseColor("#111318"),
                    Color.parseColor("#040407")
                },
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP
            );
            bodyPaint.setShader(obsFill);
            canvas.drawCircle(cx, cy, radius, bodyPaint);
        }

        // 3. Top curved specular 3D glass highlight
        LinearGradient spec = new LinearGradient(
            cx, cy - radius, cx, cy + radius * 0.1f,
            new int[]{
                Color.argb(liquidGlass ? 135 : 88, 255, 255, 255),
                Color.argb(0, 255, 255, 255)
            },
            null,
            Shader.TileMode.CLAMP
        );
        specularPaint.setShader(spec);
        canvas.drawCircle(cx, cy - radius * 0.18f, radius * 0.74f, specularPaint);

        // 4. Crisp animated rotating neon border ring around the circle
        int strokePx = Math.max(2, (int) (radius * 0.085f));
        ringPaint.setStrokeWidth(strokePx);
        if (cachedSweep == null || lastSize != (int) radius || cachedPrimary != c1 || cachedSecondary != c2 || cachedAccent != c3) {
            cachedSweep = new SweepGradient(cx, cy, new int[]{c1, c2, c3, c1}, new float[]{0f, 0.36f, 0.72f, 1f});
            lastSize = (int) radius;
            cachedPrimary = c1;
            cachedSecondary = c2;
            cachedAccent = c3;
        }
        sweepMatrix.setRotate(dynAngle, cx, cy);
        cachedSweep.setLocalMatrix(sweepMatrix);
        ringPaint.setShader(cachedSweep);
        ringPaint.setAlpha(lightEffects ? 245 : 150);
        canvas.drawCircle(cx, cy, radius, ringPaint);

        if (liquidGlass) {
            glassRimPaint.setStrokeWidth(Math.max(1.2f, radius * 0.032f));
            glassRimPaint.setColor(Color.argb(150, 255, 255, 255));
            canvas.drawCircle(cx, cy, radius - strokePx * 0.85f, glassRimPaint);
        }

        // 5. App Icon OR glowing 9-dot App Drawer icon
        if (appItem != null && appItem.isSpecialDrawer()) {
            drawerDotPaint.setColor(liquidGlass ? Color.WHITE : c3);
            float step = radius * 0.30f;
            float dotR = Math.max(2.6f, radius * 0.095f);
            for (int row = -1; row <= 1; row++) {
                for (int col = -1; col <= 1; col++) {
                    canvas.drawCircle(cx + col * step, cy + row * step, dotR, drawerDotPaint);
                }
            }
        } else if (iconBitmap != null && !iconBitmap.isRecycled()) {
            float iconHalf = radius * 0.72f;
            android.graphics.RectF dst = new android.graphics.RectF(cx - iconHalf, cy - iconHalf, cx + iconHalf, cy + iconHalf);
            canvas.drawBitmap(iconBitmap, null, dst, iconPaint);
        }

        // 6. Optional clean label beneath the orb
        if (showLabel && appItem != null && !TextUtils.isEmpty(appItem.label)) {
            float ts = Math.max(10f, orbArea * 0.14f);
            labelPaint.setTextSize(ts);
            CharSequence clipped = TextUtils.ellipsize(appItem.label, labelPaint, w * 0.94f, TextUtils.TruncateAt.END);
            canvas.drawText(clipped, 0, clipped.length(), cx, h - labelSpace * 0.22f, labelPaint);
        }
    }
}
