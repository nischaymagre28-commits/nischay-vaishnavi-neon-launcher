package com.nv.neonlauncher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Top circular hero frame supporting both:
 * - Left: Streetwear Bunny sticker with animated rotating blue/violet neon ring
 * - Right: "Nischay & Vaishnavi" red heart emblem with heartbeat glow pulse,
 *   luminous shimmer sweep, and interactive floating heart burst on tap!
 */
public class NeonHeroFrameView extends View {

    private static class BurstHeart {
        float x, y, vx, vy, size, life, maxLife;
    }

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerGlassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint heartPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final Path heartPath = new Path();
    private final Matrix sweepMatrix = new Matrix();
    private final RectF dstRect = new RectF();
    private final List<BurstHeart> bursts = new ArrayList<>();
    private final Random random = new Random();

    private final boolean isCoupleBadge;
    private Bitmap artBitmap;
    private ThemeConfig theme = ThemeConfig.get(0);
    private boolean liquidGlass = false;
    private boolean lightEffects = true;
    private long startMs = SystemClock.uptimeMillis();
    private float sharedPhase = 0f;

    public NeonHeroFrameView(Context context, int drawableResId, boolean isCoupleBadge) {
        super(context);
        this.isCoupleBadge = isCoupleBadge;
        ringPaint.setStyle(Paint.Style.STROKE);
        try {
            this.artBitmap = BitmapFactory.decodeResource(getResources(), drawableResId);
        } catch (Throwable ignored) {
        }
        setWillNotDraw(false);
    }

    public void updateStyle(ThemeConfig theme, boolean liquidGlass, boolean lightEffects) {
        this.theme = theme != null ? theme : ThemeConfig.get(0);
        this.liquidGlass = liquidGlass;
        this.lightEffects = lightEffects;
        invalidate();
    }

    public void setSharedPhase(float phaseDeg) {
        this.sharedPhase = phaseDeg;
        invalidate();
    }

    public void triggerSparkBurst() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        for (int i = 0; i < 14; i++) {
            BurstHeart bh = new BurstHeart();
            float ang = (float) (Math.PI * 2.0 * i / 14.0 + random.nextFloat() * 0.4f);
            float spd = 1.8f + random.nextFloat() * 3.4f;
            bh.x = cx;
            bh.y = cy;
            bh.vx = (float) Math.cos(ang) * spd;
            bh.vy = (float) Math.sin(ang) * spd - 1.2f;
            bh.size = 6f + random.nextFloat() * 9f;
            bh.maxLife = 0.85f + random.nextFloat() * 0.45f;
            bh.life = 0f;
            bursts.add(bh);
        }
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start();
        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            animate().scaleX(1.0f).scaleY(1.0f).setDuration(220).start();
            triggerSparkBurst();
        } else if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            animate().scaleX(1.0f).scaleY(1.0f).setDuration(180).start();
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float t = (SystemClock.uptimeMillis() - startMs) / 1000f;
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = Math.min(w, h) * 0.41f;

        int ringA = isCoupleBadge ? theme.badgeGlow : theme.getDynamicPrimary(sharedPhase);
        int ringB = isCoupleBadge ? Color.parseColor("#FF6B8A") : theme.getDynamicSecondary(sharedPhase);
        int ringC = isCoupleBadge ? Color.parseColor("#FF1744") : theme.getDynamicAccent(sharedPhase);

        // Heartbeat / gentle breathing scale for the emblem artwork
        float pulseScale = isCoupleBadge
            ? (1.0f + 0.032f * (float) Math.sin(t * 3.6f) + 0.015f * (float) Math.sin(t * 7.2f))
            : (1.0f + 0.024f * (float) Math.sin(t * 2.2f));
        float floatY = isCoupleBadge ? 0f : (float) Math.sin(t * 2.0f) * (radius * 0.028f);

        // 1. Multi-layer animated neon outer glow
        if (lightEffects) {
            float glowPulse = 0.85f + 0.18f * (float) Math.sin(t * (isCoupleBadge ? 3.2f : 2.3f));
            float outerR = radius * (1.24f + 0.06f * glowPulse);
            RadialGradient glow = new RadialGradient(
                cx, cy, outerR,
                new int[]{
                    Color.argb(200, Color.red(ringA), Color.green(ringA), Color.blue(ringA)),
                    Color.argb(115, Color.red(ringB), Color.green(ringB), Color.blue(ringB)),
                    Color.argb(0, Color.red(ringA), Color.green(ringA), Color.blue(ringA))
                },
                new float[]{0.64f, 0.84f, 1f},
                Shader.TileMode.CLAMP
            );
            glowPaint.setShader(glow);
            canvas.drawCircle(cx, cy, outerR, glowPaint);
        }

        // 2. Inner circle background (AMOLED dark OR translucent Liquid Glass)
        if (liquidGlass) {
            LinearGradient glass = new LinearGradient(
                cx - radius, cy - radius, cx + radius, cy + radius,
                new int[]{Color.argb(80, 255, 255, 255), Color.argb(40, Color.red(ringA), Color.green(ringA), Color.blue(ringA)), Color.argb(65, 10, 12, 22)},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP
            );
            innerGlassPaint.setShader(glass);
        } else {
            innerGlassPaint.setShader(null);
            innerGlassPaint.setColor(isCoupleBadge ? Color.parseColor("#18060A") : Color.parseColor("#0A0C16"));
        }
        canvas.drawCircle(cx, cy, radius, innerGlassPaint);

        // 3. Draw clipped animated artwork (Bunny OR Nischay & Vaishnavi emblem)
        if (artBitmap != null && !artBitmap.isRecycled()) {
            canvas.save();
            clipPath.reset();
            clipPath.addCircle(cx, cy, radius * 0.96f, Path.Direction.CW);
            canvas.clipPath(clipPath);

            float drawR = radius * 0.98f * pulseScale;
            dstRect.set(cx - drawR, cy - drawR + floatY, cx + drawR, cy + drawR + floatY);
            imgPaint.setAlpha(liquidGlass ? 228 : 255);
            canvas.drawBitmap(artBitmap, null, dstRect, imgPaint);

            // Animated diagonal shimmer light sweep across "Nischay & Vaishnavi" text & Bunny!
            if (lightEffects) {
                float sweepPos = ((t * 0.55f + (isCoupleBadge ? 0.35f : 0f)) % 2.4f) - 1.2f;
                float sx = cx + sweepPos * radius * 1.9f;
                LinearGradient shimmer = new LinearGradient(
                    sx - radius * 0.45f, cy - radius, sx + radius * 0.45f, cy + radius,
                    new int[]{Color.argb(0, 255, 255, 255), Color.argb(isCoupleBadge ? 65 : 42, 255, 255, 255), Color.argb(0, 255, 255, 255)},
                    null, Shader.TileMode.CLAMP
                );
                shimmerPaint.setShader(shimmer);
                canvas.drawCircle(cx, cy, radius, shimmerPaint);
            }
            canvas.restore();
        }

        // 4. Rotating animated SweepGradient neon ring
        ringPaint.setStrokeWidth(Math.max(4f, radius * 0.062f));
        SweepGradient sweep = new SweepGradient(cx, cy, new int[]{ringA, ringB, ringC, ringA}, new float[]{0f, 0.38f, 0.72f, 1f});
        sweepMatrix.setRotate(sharedPhase * (isCoupleBadge ? -1.1f : 1.0f), cx, cy);
        sweep.setLocalMatrix(sweepMatrix);
        ringPaint.setShader(sweep);
        canvas.drawCircle(cx, cy, radius, ringPaint);

        // 5. Interactive tap heart/spark bursts
        if (!bursts.isEmpty()) {
            Iterator<BurstHeart> it = bursts.iterator();
            while (it.hasNext()) {
                BurstHeart bh = it.next();
                bh.x += bh.vx;
                bh.y += bh.vy;
                bh.vy -= 0.04f;
                bh.life += 0.028f;
                if (bh.life >= bh.maxLife) {
                    it.remove();
                    continue;
                }
                int a = (int) (255 * (1f - bh.life / bh.maxLife));
                heartPaint.setColor(Color.argb(a, Color.red(ringA), Color.green(ringA), Color.blue(ringA)));
                if (isCoupleBadge) {
                    drawHeart(canvas, bh.x, bh.y, bh.size, heartPaint);
                } else {
                    canvas.drawCircle(bh.x, bh.y, bh.size * 0.45f, heartPaint);
                }
            }
        }
    }

    private void drawHeart(Canvas canvas, float cx, float cy, float s, Paint p) {
        heartPath.reset();
        heartPath.moveTo(cx, cy + s * 0.6f);
        heartPath.cubicTo(cx - s * 1.15f, cy - s * 0.15f, cx - s * 0.55f, cy - s * 1.05f, cx, cy - s * 0.3f);
        heartPath.cubicTo(cx + s * 0.55f, cy - s * 1.05f, cx + s * 1.15f, cy - s * 0.15f, cx, cy + s * 0.6f);
        heartPath.close();
        canvas.drawPath(heartPath, p);
    }
}
