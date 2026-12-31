package com.nv.neonlauncher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppRepository {

    public interface LoadCallback {
        void onAppsLoaded(List<AppItem> allApps, List<AppItem> dockApps);
    }

    // Priority order matching the exact apps shown in the user's reference photo
    private static final List<String[]> PHOTO_PRIORITY = Arrays.asList(
        new String[]{"com.google.android.googlequicksearchbox", "google"},
        new String[]{"com.instagram.android", "instagram"},
        new String[]{"com.whatsapp", "com.whatsapp.w4b", "whatsapp"},
        new String[]{"com.snapchat.android", "snapchat"},
        new String[]{"com.google.android.apps.photos", "com.sec.android.gallery3d", "com.miui.gallery", "com.coloros.gallery3d", "com.oneplus.gallery", "gallery", "photos"},
        new String[]{"com.google.android.dialer", "com.samsung.android.dialer", "com.android.dialer", "com.android.contacts", "phone", "dialer"},
        new String[]{"com.android.settings", "settings"},
        new String[]{"com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms", "messages", "messaging"},
        new String[]{"com.twitter.android", "x"},
        new String[]{"com.google.android.youtube", "youtube"}
    );

    private static AppRepository instance;
    private final Context appContext;
    private final PackageManager pm;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> iconCache;

    private List<AppItem> cachedAllApps = new ArrayList<>();
    private List<AppItem> cachedDockApps = new ArrayList<>();

    private AppRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.pm = this.appContext.getPackageManager();
        int maxKb = (int) (Runtime.getRuntime().maxMemory() / 1024L);
        int cacheKb = Math.min(Math.max(maxKb / 10, 4096), 16384);
        this.iconCache = new LruCache<String, Bitmap>(cacheKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
    }

    public static synchronized AppRepository getInstance(Context context) {
        if (instance == null) {
            instance = new AppRepository(context);
        }
        return instance;
    }

    public void clearIconCache() {
        iconCache.evictAll();
    }

    public void loadAppsAsync(final LoadCallback callback) {
        executor.execute(() -> {
            List<AppItem> loaded = queryAllLaunchableApps();
            List<AppItem> dock = buildDockApps(loaded);
            cachedAllApps = loaded;
            cachedDockApps = dock;
            mainHandler.post(() -> {
                if (callback != null) {
                    callback.onAppsLoaded(new ArrayList<>(loaded), new ArrayList<>(dock));
                }
            });
        });
    }

    public List<AppItem> getCachedAllApps() {
        return new ArrayList<>(cachedAllApps);
    }

    private List<AppItem> queryAllLaunchableApps() {
        List<AppItem> result = new ArrayList<>();
        try {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
            String selfPkg = appContext.getPackageName();
            Map<String, Boolean> seen = new HashMap<>();

            if (resolved != null) {
                for (ResolveInfo ri : resolved) {
                    try {
                        if (ri == null || ri.activityInfo == null) continue;
                        String pkg = ri.activityInfo.packageName;
                        String act = ri.activityInfo.name;
                        if (pkg == null || act == null || pkg.equals(selfPkg)) continue;
                        String key = pkg + "/" + act;
                        if (seen.containsKey(key)) continue;
                        seen.put(key, true);

                        CharSequence labelCs = ri.loadLabel(pm);
                        String label = labelCs != null ? labelCs.toString().trim() : pkg;
                        int flags = ri.activityInfo.applicationInfo != null ? ri.activityInfo.applicationInfo.flags : 0;
                        boolean isSys = (flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                        result.add(new AppItem(label, pkg, act, isSys));
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }

        // Sort: Photo priority apps first, then alphabetical for all remaining system & user apps
        Collections.sort(result, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                int pa = getPriorityRank(a);
                int pb = getPriorityRank(b);
                if (pa != pb) return Integer.compare(pa, pb);
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        return result;
    }

    private int getPriorityRank(AppItem item) {
        String pkg = item.packageName.toLowerCase(Locale.US);
        String lbl = item.label.toLowerCase(Locale.US);
        for (int i = 0; i < PHOTO_PRIORITY.size(); i++) {
            for (String match : PHOTO_PRIORITY.get(i)) {
                if (pkg.equals(match) || lbl.equals(match)) {
                    return i;
                }
            }
        }
        return 100;
    }

    private List<AppItem> buildDockApps(List<AppItem> all) {
        List<AppItem> dock = new ArrayList<>();
        // Pick Phone, Messages, Chrome/Browser, Camera, and App Drawer button (5 slots inside neon dock!)
        AppItem phone = findFirst(all, new String[]{"dialer", "phone", "contacts"});
        AppItem msg = findFirst(all, new String[]{"messaging", "mms", "message"});
        AppItem browser = findFirst(all, new String[]{"chrome", "browser", "googlequicksearchbox", "firefox"});
        AppItem camera = findFirst(all, new String[]{"camera", "cam"});

        if (phone != null) dock.add(phone);
        if (msg != null && !dock.contains(msg)) dock.add(msg);
        if (browser != null && !dock.contains(browser)) dock.add(browser);
        if (camera != null && !dock.contains(camera)) dock.add(camera);

        // Fill up to 4 real apps from top of list if device lacks any standard ones
        for (AppItem item : all) {
            if (dock.size() >= 4) break;
            if (!dock.contains(item)) dock.add(item);
        }
        // Always put the glowing All-Apps Drawer trigger in the center or end
        if (dock.size() >= 2) {
            dock.add(2, AppItem.createDrawerButton());
        } else {
            dock.add(AppItem.createDrawerButton());
        }
        return dock;
    }

    private AppItem findFirst(List<AppItem> all, String[] keywords) {
        for (String kw : keywords) {
            for (AppItem item : all) {
                if (item.packageName.toLowerCase(Locale.US).contains(kw) ||
                    item.label.toLowerCase(Locale.US).contains(kw)) {
                    return item;
                }
            }
        }
        return null;
    }

    public Bitmap getStyledIcon(AppItem item, int iconStyle, ThemeConfig theme, int sizePx) {
        if (item == null || item.isSpecialDrawer()) return null;
        String key = item.getCacheKey(iconStyle, theme.id) + "@" + sizePx;
        Bitmap cached = iconCache.get(key);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        try {
            Drawable drawable = null;
            try {
                drawable = pm.getActivityIcon(new android.content.ComponentName(item.packageName, item.activityName));
            } catch (Throwable t) {
                drawable = pm.getApplicationIcon(item.packageName);
            }
            if (drawable == null) return null;

            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);

            if (iconStyle == LauncherPrefs.ICON_STYLE_ORIGINAL_GLOSS) {
                Path clip = new Path();
                clip.addCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.45f, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                Bitmap raw = drawableToBitmapFull(drawable, sizePx);
                ColorMatrix sat = new ColorMatrix();
                sat.setSaturation(1.22f);
                Paint vibrantPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                vibrantPaint.setColorFilter(new ColorMatrixColorFilter(sat));
                c.drawBitmap(raw, new Rect(0, 0, sizePx, sizePx), new Rect(0, 0, sizePx, sizePx), vibrantPaint);
                raw.recycle();
                c.restore();
            } else if (iconStyle == LauncherPrefs.ICON_STYLE_NEON_OUTLINE) {
                Bitmap raw = drawableToBitmap(drawable, sizePx);
                Bitmap mono = convertToCleanGlyph(raw, theme.primaryGlow);
                c.drawBitmap(mono, 0, 0, null);
                raw.recycle();
                mono.recycle();
            } else if (iconStyle == LauncherPrefs.ICON_STYLE_LIQUID_CRYSTAL) {
                int pad = (int) (sizePx * 0.14f);
                drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad);
                drawable.draw(c);
            } else {
                // Photo-match Obsidian Monochrome: crisp bright silver-white glyph (red accent for Messages like photo!)
                boolean isMessages = item.packageName.toLowerCase(Locale.US).contains("messag")
                        || item.packageName.toLowerCase(Locale.US).contains("mms");
                int targetTint = isMessages ? Color.parseColor("#FF3B4D") : Color.parseColor("#E6EAF4");
                Bitmap raw = drawableToBitmap(drawable, sizePx);
                Bitmap mono = convertToCleanGlyph(raw, targetTint);
                c.drawBitmap(mono, 0, 0, null);
                raw.recycle();
                mono.recycle();
            }

            iconCache.put(key, bmp);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private Bitmap drawableToBitmap(Drawable d, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        int pad = (int) (size * 0.10f);
        d.setBounds(pad, pad, size - pad, size - pad);
        d.draw(c);
        return b;
    }

    private Bitmap drawableToBitmapFull(Drawable d, int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        d.setBounds(0, 0, size, size);
        d.draw(c);
        return b;
    }

    /**
     * Converts any app icon (adaptive, white-bg, or vector) into a sleek monochrome
     * metallic/neon emblem that looks authentic inside the glossy black circular orbs.
     */
    private Bitmap convertToCleanGlyph(Bitmap src, int tintColor) {
        int s = src.getWidth();
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        // First convert to bright high-contrast grayscale
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(0f);
        // Contrast boost matrix
        float contrast = 1.45f;
        float translate = (-0.5f * contrast + 0.5f) * 255f + 24f;
        ColorMatrix contrastCm = new ColorMatrix(new float[]{
            contrast, 0, 0, 0, translate,
            0, contrast, 0, 0, translate,
            0, 0, contrast, 0, translate,
            0, 0, 0, 1, 0
        });
        cm.postConcat(contrastCm);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        Path clip = new Path();
        clip.addCircle(s / 2f, s / 2f, s * 0.42f, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawBitmap(src, new Rect(0, 0, s, s), new Rect(0, 0, s, s), p);
        c.restore();

        // Soft tint blend preserving highlights (so white glyphs stay glowing bright)
        Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tintPaint.setColorFilter(new PorterDuffColorFilter(tintColor, PorterDuff.Mode.SRC_ATOP));
        tintPaint.setAlpha(185);
        Bitmap tinted = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(tinted);
        tc.drawBitmap(out, 0, 0, null);
        tc.drawBitmap(out, 0, 0, tintPaint);
        out.recycle();
        return tinted;
    }

    public boolean launchApp(Context ctx, AppItem item) {
        if (item == null || item.isSpecialDrawer()) return false;
        try {
            Intent intent = item.buildLaunchIntent();
            ctx.startActivity(intent);
            return true;
        } catch (Throwable t) {
            try {
                Intent fallback = pm.getLaunchIntentForPackage(item.packageName);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(fallback);
                    return true;
                }
            } catch (Throwable ignored) {
            }
            return false;
        }
    }
}
