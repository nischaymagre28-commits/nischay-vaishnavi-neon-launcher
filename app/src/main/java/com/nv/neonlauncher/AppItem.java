package com.nv.neonlauncher;

import android.content.Intent;
import android.graphics.Bitmap;

public class AppItem {
    public final String label;
    public final String packageName;
    public final String activityName;
    public final boolean isSystemApp;
    public final boolean isDrawerButton;
    public Bitmap cachedIcon;

    public AppItem(String label, String packageName, String activityName, boolean isSystemApp) {
        this.label = label != null ? label : "";
        this.packageName = packageName != null ? packageName : "";
        this.activityName = activityName != null ? activityName : "";
        this.isSystemApp = isSystemApp;
        this.isDrawerButton = false;
    }

    public static AppItem createDrawerButton() {
        AppItem item = new AppItem("Apps", "__drawer__", "", true);
        return item;
    }

    public boolean isSpecialDrawer() {
        return "__drawer__".equals(packageName);
    }

    public String getCacheKey(int iconStyle, int themeId) {
        return packageName + "/" + activityName + "#" + iconStyle + "#" + themeId;
    }

    public Intent buildLaunchIntent() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.setClassName(packageName, activityName);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return intent;
    }
}
