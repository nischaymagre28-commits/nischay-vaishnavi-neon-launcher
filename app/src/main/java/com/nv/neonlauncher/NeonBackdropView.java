package com.nv.neonlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/**
 * Full-screen animated backdrop rendering:
 * - Pure AMOLED black (default) OR translucent Liquid Glass tint with glass sheen
 * - Subtle ambient blue/violet/crimson neon aurora pools
 * - Floating light particles & sparkles + tiny floating hearts near the couple badge
 * - Adaptive RAM-tier particle count & lifecycle-safe pause/resume
 */
public class NeonBackdropView extends View {

    private static class Particle {
        float x, y;
        float vx, vy;
        float radius;
        float alpha;
        float phase;
        int kind; // 0=dot, 1=sparkle, 2=heart
        int colorIndex; // 0=primary, 1=secondary, 2=accent, 3=badge
    }

    private final Paint bgPaint = new Paint();
    private final Paint glassSheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auroraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path heartPath = new Path();
    private final Random random = new Random();

    private Particle[] particles = new Particle[0];
    private LauncherPrefs prefs;
    private ThemeConfig theme = ThemeConfig.get(0);
    private boolean liquidGlass = false;
    private boolean lightEffects = true;
    private boolean running = false;
    private long startMs = SystemClock.uptimeMillis();
    private float lastPhaseDeg = 0f;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            invalidate();
            long interval = prefs != null ? prefs.getFrameIntervalMs() : 16L;
            postDelayed(this, interval);
        }
    };

    public NeonBackdropView(Context context, LauncherPrefs prefs) {
        super(context);
        this.prefs = prefs;
        applyConfig();
        setWillNotDraw(false);
    }

    public void applyConfig() {
        if (prefs == null) return;
        this.liquidGlass = prefs.isLiquidGlass();
        this.lightEffects = prefs.isLightEffectsEnabled();
        this.theme = ThemeConfig.get(prefs.getThemeId());
        initParticles(prefs.getEffectiveParticleCount());
        invalidate();
    }

    private void initParticles(int count) {
        particles = new Particle[count];
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.x = random.nextFloat();
            p.y = random.nextFloat();
            p.vx = (random.nextFloat() - 0.5f) * 0.0007f;
            p.vy = -0.0006f - random.nextFloat() * 0.0014f;
            p.radius = 1.6f + random.nextFloat() * 3.8f;
            p.alpha = 0.25f + random.nextFloat() * 0.65f;
            p.phase = random.nextFloat() * 6.28f;
            if (i % 7 == 0) {
                p.kind = 2; // tiny floating heart
                p.colorIndex = 3;
                p.x = 0.50f + random.nextFloat() * 0.45f;
                p.y = 0.02f + random.nextFloat() * 0.28f;
                p.vy = -0.0009f - random.nextFloat() * 0.0010f;
            } else if (i % 3 == 0) {
                p.kind = 1; // sparkle star
                p.colorIndex = random.nextInt(3);
            } else {
                p.kind = 0;
                p.colorIndex = random.nextInt(3);
            }
            particles[i] = p;
        }
    }

    public void startAnim() {
        if (running) return;
        running = true;
        removeCallbacks(tickRunnable);
        post(tickRunnable);
    }

    public void stopAnim() {
        running = false;
        removeCallbacks(tickRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnim();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float t = (SystemClock.uptimeMillis() - startMs) / 1000f;
        lastPhaseDeg = t * 38f;

        int c1 = theme.getDynamicPrimary(lastPhaseDeg);
        int c2 = theme.getDynamicSecondary(lastPhaseDeg);
        int c3 = theme.getDynamicAccent(lastPhaseDeg);
        int cb = theme.badgeGlow;

        // Base background: Pure AMOLED black OR translucent Liquid Glass tint
        if (liquidGlass) {
            bgPaint.setColor(theme.glassTint);
            canvas.drawRect(0, 0, w, h, bgPaint);

            // Animated diagonal liquid glass specular wave
            float shift = (float) Math.sin(t * 0.55f) * w * 0.18f;
            LinearGradient sheen = new LinearGradient(
                shift, 0, w + shift, h,
                new int[]{
                    Color.argb(42, 255, 255, 255),
                    Color.argb(10, 140, 210, 255),
                    Color.argb(0, 255, 255, 255),
                    Color.argb(26, 255, 255, 255)
                },
                new float[]{0f, 0.35f, 0.72f, 1f},
                Shader.TileMode.CLAMP
            );
            glassSheenPaint.setShader(sheen);
            canvas.drawRect(0, 0, w, h, glassSheenPaint);
        } else {
            bgPaint.setColor(Color.BLACK);
            canvas.drawRect(0, 0, w, h, bgPaint);
        }

        if (!lightEffects) return;

        // Soft pulsing ambient aurora pools matching the photo lighting
        float pulse = 0.85f + 0.15f * (float) Math.sin(t * 1.6f);
        drawAurora(canvas, w * 0.27f, h * 0.13f, w * 0.48f * pulse, c1, liquidGlass ? 48 : 56);
        drawAurora(canvas, w * 0.74f, h * 0.13f, w * 0.44f * pulse, cb, liquidGlass ? 44 : 52);
        drawAurora(canvas, w * 0.50f, h * 0.90f, w * 0.62f, c2, liquidGlass ? 44 : 50);
        // Subtle drifting side neon light stream
        float driftY = h * (0.45f + 0.14f * (float) Math.sin(t * 0.7f));
        drawAurora(canvas, w * (0.20f + 0.60f * (0.5f + 0.5f * (float) Math.cos(t * 0.45f))), driftY, w * 0.36f, c3, 22);

        // Update & draw floating light particles
        for (Particle p : particles) {
            p.x += p.vx;
            p.y += p.vy;
            if (p.kind == 2) {
                // Keep hearts orbiting softly around the top-right Nischay & Vaishnavi emblem
                if (p.y < 0.01f || p.x < 0.46f || p.x > 0.98f) {
                    p.x = 0.54f + random.nextFloat() * 0.38f;
                    p.y = 0.23f + random.nextFloat() * 0.05f;
                }
            } else {
                if (p.y < -0.02f) {
                    p.y = 1.02f;
                    p.x = random.nextFloat();
                }
                if (p.x < -0.02f) p.x = 1.02f;
                if (p.x > 1.02f) p.x = -0.02f;
            }

            float twinkle = 0.5f + 0.5f * (float) Math.sin(t * 3.0f + p.phase);
            int alpha = Math.max(0, Math.min(255, (int) (p.alpha * twinkle * 220)));
            int baseColor = p.colorIndex == 0 ? c1 : (p.colorIndex == 1 ? c2 : (p.colorIndex == 2 ? c3 : cb));
            particlePaint.setColor(Color.argb(alpha, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor)));

            float px = p.x * w;
            float py = p.y * h;
            if (p.kind == 2) {
                drawTinyHeart(canvas, px, py, p.radius * 1.45f, particlePaint);
            } else if (p.kind == 1) {
                float r = p.radius * (0.9f + 0.4f * twinkle);
                canvas.drawLine(px - r * 1.8f, py, px + r * 1.8f, py, particlePaint);
                canvas.drawLine(px, py - r * 1.8f, px, py + r * 1.8f, particlePaint);
                canvas.drawCircle(px, py, r * 0.55f, particlePaint);
            } else {
                canvas.drawCircle(px, py, p.radius, particlePaint);
            }
        }
    }

    private void drawAurora(Canvas canvas, float cx, float cy, float radius, int color, int centerAlpha) {
        RadialGradient rg = new RadialGradient(
            cx, cy, Math.max(1f, radius),
            new int[]{
                Color.argb(centerAlpha, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(centerAlpha / 3, Color.red(color), Color.green(color), Color.blue(color)),
                Color.argb(0, Color.red(color), Color.green(color), Color.blue(color))
            },
            new float[]{0f, 0.48f, 1f},
            Shader.TileMode.CLAMP
        );
        auroraPaint.setShader(rg);
        canvas.drawCircle(cx, cy, radius, auroraPaint);
    }

    private void drawTinyHeart(Canvas canvas, float cx, float cy, float s, Paint p) {
        heartPath.reset();
        heartPath.moveTo(cx, cy + s * 0.6f);
        heartPath.cubicTo(cx - s * 1.2f, cy - s * 0.2f, cx - s * 0.6f, cy - s * 1.1f, cx, cy - s * 0.35f);
        heartPath.cubicTo(cx + s * 0.6f, cy - s * 1.1f, cx + s * 1.2f, cy - s * 0.2f, cx, cy + s * 0.6f);
        heartPath.close();
        canvas.drawPath(heartPath, p);
    }
}
