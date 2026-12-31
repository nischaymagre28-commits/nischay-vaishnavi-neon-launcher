package com.nv.neonlauncher;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.util.Log;

/**
 * Application class with global crash-guard and adaptive RAM tier detection
 * for smooth lag-free operation on 2GB, 4GB, 6GB, and 8GB+ Android devices.
 */
public class NVApplication extends Application {
    private static final String TAG = "NVLauncher";
    private static NVApplication instance;
    private int ramTier = 2; // 1 = Low (<=2.5GB), 2 = Mid (3-5GB), 3 = High (6GB+)
    private long totalRamMb = 4096;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        detectRamTier();
        installCrashGuard();
    }

    public static NVApplication getInstance() {
        return instance;
    }

    private void detectRamTier() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                totalRamMb = mi.totalMem / (1024L * 1024L);
                if (am.isLowRamDevice() || totalRamMb <= 2600L) {
                    ramTier = 1; // 2GB RAM optimized mode
                } else if (totalRamMb <= 5200L) {
                    ramTier = 2; // 4GB RAM balanced mode
                } else {
                    ramTier = 3; // 6GB / 8GB+ Ultra mode
                }
            }
        } catch (Throwable t) {
            ramTier = 2;
        }
    }

    public int getRamTier() {
        return ramTier;
    }

    public long getTotalRamMb() {
        return totalRamMb;
    }

    public String getRamProfileLabel() {
        if (ramTier == 1) return "2GB Lite Optimized";
        if (ramTier == 2) return "4GB Balanced Smooth";
        return totalRamMb >= 7000 ? "8GB+ Ultra Glow" : "6GB High Glow";
    }

    private void installCrashGuard() {
        final Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                Log.e(TAG, "Caught unhandled exception safely on thread " + thread.getName(), throwable);
                if (defaultHandler != null && !"main".equals(thread.getName())) {
                    // Swallow non-fatal background thread crashes cleanly so launcher never dies
                    return;
                }
            } catch (Throwable ignored) {
            }
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });
    }
}
