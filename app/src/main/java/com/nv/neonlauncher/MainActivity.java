package com.nv.neonlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private LauncherPrefs prefs;
    private AppRepository repo;
    private ThemeConfig activeTheme;

    private FrameLayout rootLayout;
    private NeonBackdropView backdropView;
    private LinearLayout mainColumn;
    private TextView liquidGlassToggleChip;
    private TextView settingsChip;
    private NeonHeroFrameView bunnyFrame;
    private NeonHeroFrameView coupleFrame;
    private GridView homeGrid;
    private NeonDockBarView dockBar;
    private ImageView stickerLeft;
    private ImageView stickerCenter;
    private ImageView stickerRight;

    // All-Apps Drawer Overlay
    private FrameLayout drawerOverlay;
    private LinearLayout drawerPanel;
    private EditText drawerSearchInput;
    private GridView drawerGrid;
    private TextView tabAll, tabUser, tabSystem;
    private int drawerFilterMode = 0; // 0=All, 1=Installed, 2=System
    private boolean drawerOpen = false;

    private List<AppItem> allApps = new ArrayList<>();
    private List<AppItem> homeApps = new ArrayList<>();
    private List<AppItem> dockApps = new ArrayList<>();
    private List<AppItem> filteredDrawerApps = new ArrayList<>();

    private OrbGridAdapter homeAdapter;
    private OrbGridAdapter drawerAdapter;
    private final List<NeonCircleOrbView> dockOrbs = new ArrayList<>();

    // Shared animation loop (1 central ticker = lag-free on 2GB, 4GB, 6GB, 8GB+ RAM!)
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private boolean isResumed = false;
    private long animStartMs = SystemClock.uptimeMillis();
    private float currentPhaseDeg = 0f;

    private GestureDetector gestureDetector;

    private final Runnable sharedAnimTick = new Runnable() {
        @Override
        public void run() {
            if (!isResumed) return;
            float t = (SystemClock.uptimeMillis() - animStartMs) / 1000f;
            currentPhaseDeg = (t * 48f) % 360f;

            if (bunnyFrame != null) bunnyFrame.setSharedPhase(currentPhaseDeg);
            if (coupleFrame != null) coupleFrame.setSharedPhase(currentPhaseDeg);
            if (dockBar != null) dockBar.setSharedPhase(currentPhaseDeg);

            // Animated levitation & subtle breathing on the 3 bottom anime stickers
            if (stickerLeft != null) {
                stickerLeft.setTranslationY((float) Math.sin(t * 2.1f) * dp(5f));
                float s = 1f + 0.025f * (float) Math.sin(t * 2.5f);
                stickerLeft.setScaleX(s);
                stickerLeft.setScaleY(s);
            }
            if (stickerCenter != null) {
                stickerCenter.setTranslationY((float) Math.sin(t * 1.8f + 1.2f) * dp(3f));
                float s = 1f + 0.022f * (float) Math.sin(t * 2.2f + 0.8f);
                stickerCenter.setScaleX(s);
                stickerCenter.setScaleY(s);
            }
            if (stickerRight != null) {
                stickerRight.setTranslationY((float) Math.sin(t * 2.3f + 2.4f) * dp(5f));
                float s = 1f + 0.025f * (float) Math.sin(t * 2.7f + 1.5f);
                stickerRight.setScaleX(s);
                stickerRight.setScaleY(s);
            }

            // Update visible home orbs' rotating blue neon rings smoothly
            if (!drawerOpen && homeGrid != null) {
                int count = homeGrid.getChildCount();
                for (int i = 0; i < count; i++) {
                    View v = homeGrid.getChildAt(i);
                    if (v instanceof NeonCircleOrbView) {
                        ((NeonCircleOrbView) v).setSharedPhase(currentPhaseDeg + i * 26f);
                    }
                }
            }
            for (int i = 0; i < dockOrbs.size(); i++) {
                dockOrbs.get(i).setSharedPhase(currentPhaseDeg + i * 42f);
            }

            long interval = prefs != null ? Math.max(20L, prefs.getFrameIntervalMs()) : 24L;
            animHandler.postDelayed(this, interval);
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadApps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new LauncherPrefs(this);
        repo = AppRepository.getInstance(this);
        activeTheme = ThemeConfig.get(prefs.getThemeId());

        setupTransparentSystemBars();
        buildUi();
        registerPackageReceiver();
        loadApps();
        playEntranceAnimation();
    }

    private void setupTransparentSystemBars() {
        try {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                );
            }
        } catch (Throwable ignored) {
        }
    }

    private void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.TRANSPARENT);

        // 1. Full-screen Animated Backdrop (AMOLED black or Liquid Glass transparent UI)
        backdropView = new NeonBackdropView(this, prefs);
        rootLayout.addView(backdropView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Swipe up gesture opens the full All-Apps drawer
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 != null && e2 != null) {
                    float dy = e1.getY() - e2.getY();
                    if (dy > dp(70) && velocityY < -400 && !drawerOpen) {
                        openDrawer();
                        return true;
                    }
                    if (dy < -dp(70) && velocityY > 400 && drawerOpen) {
                        closeDrawer();
                        return true;
                    }
                }
                return false;
            }
        });

        // 2. Main Vertical Home Layout
        mainColumn = new LinearLayout(this);
        mainColumn.setOrientation(LinearLayout.VERTICAL);
        mainColumn.setPadding(dp(12), getStatusBarHeight() + dp(4), dp(12), getNavBarHeight() + dp(10));
        rootLayout.addView(mainColumn, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top Compact Controls Strip (Liquid Glass ON/OFF + Theme/Settings)
        LinearLayout topControls = new LinearLayout(this);
        topControls.setOrientation(LinearLayout.HORIZONTAL);
        topControls.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        topControls.setPadding(dp(4), 0, dp(4), dp(2));

        liquidGlassToggleChip = createTopChip("");
        liquidGlassToggleChip.setOnClickListener(v -> {
            boolean next = !prefs.isLiquidGlass();
            prefs.setLiquidGlass(next);
            applyThemeAndGlassMode(true);
            Toast.makeText(this,
                next ? "Liquid Glass Transparent UI: ON" : "AMOLED Neon Dark UI: ON",
                Toast.LENGTH_SHORT).show();
        });
        topControls.addView(liquidGlassToggleChip);

        View spacer = new View(this);
        topControls.addView(spacer, new LinearLayout.LayoutParams(dp(8), 1));

        settingsChip = createTopChip("Themes & UI");
        settingsChip.setOnClickListener(v -> openSettingsDialog());
        topControls.addView(settingsChip);

        mainColumn.addView(topControls, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 3. Top Hero Header Row (Exact Photo Match: Bunny Left + Nischay & Vaishnavi Right)
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(LinearLayout.HORIZONTAL);
        heroRow.setGravity(Gravity.CENTER);
        heroRow.setPadding(dp(2), dp(2), dp(2), dp(4));

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int heroSize = Math.min((int) (screenW * 0.43f), dp(176));

        bunnyFrame = new NeonHeroFrameView(this, R.drawable.sticker_bunny, false);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(heroSize, heroSize);
        bLp.rightMargin = dp(4);
        heroRow.addView(bunnyFrame, bLp);

        coupleFrame = new NeonHeroFrameView(this, R.drawable.badge_couple, true);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(heroSize, heroSize);
        cLp.leftMargin = dp(4);
        heroRow.addView(coupleFrame, cLp);

        mainColumn.addView(heroRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4. Main 4-Column Glowing App Grid (fills photo apps + blank boxes with ALL other apps!)
        homeGrid = new GridView(this);
        homeGrid.setNumColumns(4);
        homeGrid.setVerticalSpacing(dp(4));
        homeGrid.setHorizontalSpacing(dp(2));
        homeGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        homeGrid.setSelector(android.R.color.transparent);
        homeGrid.setVerticalScrollBarEnabled(false);
        homeGrid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        homeGrid.setPadding(dp(4), dp(4), dp(4), dp(4));
        homeGrid.setClipToPadding(false);

        homeAdapter = new OrbGridAdapter(true);
        homeGrid.setAdapter(homeAdapter);
        homeGrid.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < homeApps.size()) {
                launchWithAnim(homeApps.get(position), view);
            }
        });
        homeGrid.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < homeApps.size()) {
                showAppOptionsDialog(homeApps.get(position));
                return true;
            }
            return false;
        });

        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        mainColumn.addView(homeGrid, gridLp);

        // 5. Bottom Zone: Animated 3-Character Sticker Trio perched right on the Glowing Dock Bar
        FrameLayout bottomZone = new FrameLayout(this);
        int dockHeight = dp(82);
        int stickerZoneHeight = dp(164);

        // Dock Bar pill at bottom
        dockBar = new NeonDockBarView(this);
        dockBar.setGravity(Gravity.CENTER);
        dockBar.setPadding(dp(16), dp(8), dp(16), dp(8));
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dockHeight, Gravity.BOTTOM);
        dockLp.leftMargin = dp(4);
        dockLp.rightMargin = dp(4);
        bottomZone.addView(dockBar, dockLp);

        // Left dark warrior sticker (floating smoothly above left edge of dock)
        stickerLeft = new ImageView(this);
        stickerLeft.setImageResource(R.drawable.sticker_left);
        stickerLeft.setScaleType(ImageView.ScaleType.FIT_END);
        stickerLeft.setOnClickListener(v -> bounceSticker(v));
        FrameLayout.LayoutParams slLp = new FrameLayout.LayoutParams(dp(92), dp(138), Gravity.BOTTOM | Gravity.START);
        slLp.bottomMargin = dockHeight - dp(16);
        slLp.leftMargin = dp(4);
        bottomZone.addView(stickerLeft, slLp);

        // Right crimson aura warrior sticker (floating smoothly above right edge of dock)
        stickerRight = new ImageView(this);
        stickerRight.setImageResource(R.drawable.sticker_right);
        stickerRight.setScaleType(ImageView.ScaleType.FIT_END);
        stickerRight.setOnClickListener(v -> bounceSticker(v));
        FrameLayout.LayoutParams srLp = new FrameLayout.LayoutParams(dp(92), dp(138), Gravity.BOTTOM | Gravity.END);
        srLp.bottomMargin = dockHeight - dp(16);
        srLp.rightMargin = dp(6);
        bottomZone.addView(stickerRight, srLp);

        // Center duo sitting right on the glowing top edge of the dock pill!
        stickerCenter = new ImageView(this);
        stickerCenter.setImageResource(R.drawable.sticker_center);
        stickerCenter.setScaleType(ImageView.ScaleType.FIT_END);
        stickerCenter.setOnClickListener(v -> bounceSticker(v));
        FrameLayout.LayoutParams scLp = new FrameLayout.LayoutParams(dp(116), dp(112), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        scLp.bottomMargin = dockHeight - dp(24);
        bottomZone.addView(stickerCenter, scLp);

        mainColumn.addView(bottomZone, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, stickerZoneHeight));

        // 6. Full All-Apps Drawer Overlay (hidden by default)
        buildDrawerOverlay();
        rootLayout.addView(drawerOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);
        applyThemeAndGlassMode(false);
    }

    private TextView createTopChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(12), dp(6), dp(12), dp(6));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    private void buildDrawerOverlay() {
        drawerOverlay = new FrameLayout(this);
        drawerOverlay.setVisibility(View.GONE);
        drawerOverlay.setAlpha(0f);

        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setPadding(dp(14), getStatusBarHeight() + dp(14), dp(14), getNavBarHeight() + dp(14));

        // Header row with title & close button
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("All Apps");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = createTopChip("Close");
        closeBtn.setOnClickListener(v -> closeDrawer());
        header.addView(closeBtn);
        drawerPanel.addView(header);

        // Search input
        drawerSearchInput = new EditText(this);
        drawerSearchInput.setHint("Search all system & installed apps...");
        drawerSearchInput.setHintTextColor(Color.parseColor("#88A2C4"));
        drawerSearchInput.setTextColor(Color.WHITE);
        drawerSearchInput.setTextSize(14f);
        drawerSearchInput.setSingleLine(true);
        drawerSearchInput.setPadding(dp(16), dp(10), dp(16), dp(10));
        drawerSearchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterDrawerApps(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = dp(10);
        searchLp.bottomMargin = dp(10);
        drawerPanel.addView(drawerSearchInput, searchLp);

        // Filter Tabs: All / Installed / System
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabAll = createFilterTab("All", 0);
        tabUser = createFilterTab("Installed", 1);
        tabSystem = createFilterTab("System", 2);
        tabs.addView(tabAll, tabLp());
        tabs.addView(tabUser, tabLp());
        tabs.addView(tabSystem, tabLp());
        drawerPanel.addView(tabs, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4-column glowing grid for ALL apps
        drawerGrid = new GridView(this);
        drawerGrid.setNumColumns(4);
        drawerGrid.setVerticalSpacing(dp(8));
        drawerGrid.setHorizontalSpacing(dp(2));
        drawerGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        drawerGrid.setSelector(android.R.color.transparent);
        drawerGrid.setClipToPadding(false);
        drawerGrid.setPadding(0, dp(12), 0, dp(12));
        drawerAdapter = new OrbGridAdapter(false);
        drawerGrid.setAdapter(drawerAdapter);
        drawerGrid.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < filteredDrawerApps.size()) {
                launchWithAnim(filteredDrawerApps.get(position), view);
            }
        });
        drawerGrid.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < filteredDrawerApps.size()) {
                showAppOptionsDialog(filteredDrawerApps.get(position));
                return true;
            }
            return false;
        });
        drawerPanel.addView(drawerGrid, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        drawerOverlay.addView(drawerPanel, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        updateTabStyles();
    }

    private LinearLayout.LayoutParams tabLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(4);
        lp.rightMargin = dp(4);
        return lp;
    }

    private TextView createFilterTab(String text, final int mode) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(7), dp(8), dp(7));
        tv.setOnClickListener(v -> {
            drawerFilterMode = mode;
            updateTabStyles();
            filterDrawerApps();
        });
        return tv;
    }

    private void updateTabStyles() {
        if (tabAll == null) return;
        TextView[] arr = new TextView[]{tabAll, tabUser, tabSystem};
        for (int i = 0; i < arr.length; i++) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(18));
            if (i == drawerFilterMode) {
                bg.setColor(Color.argb(110, Color.red(activeTheme.primaryGlow), Color.green(activeTheme.primaryGlow), Color.blue(activeTheme.primaryGlow)));
                bg.setStroke(dp(1.5f), activeTheme.primaryGlow);
                arr[i].setTextColor(Color.WHITE);
            } else {
                bg.setColor(Color.argb(60, 20, 24, 38));
                bg.setStroke(dp(1), Color.argb(80, 160, 180, 220));
                arr[i].setTextColor(Color.parseColor("#B0BEDE"));
            }
            arr[i].setBackground(bg);
        }
    }

    private void applyThemeAndGlassMode(boolean clearIcons) {
        activeTheme = ThemeConfig.get(prefs.getThemeId());
        boolean glass = prefs.isLiquidGlass();
        boolean fx = prefs.isLightEffectsEnabled();

        if (clearIcons) {
            repo.clearIconCache();
        }

        // Update Backdrop & all custom glowing views
        backdropView.applyConfig();
        bunnyFrame.updateStyle(activeTheme, glass, fx);
        coupleFrame.updateStyle(activeTheme, glass, fx);
        dockBar.updateStyle(activeTheme, glass, fx);

        // Top Liquid Glass toggle chip
        liquidGlassToggleChip.setText(glass ? "Glass: ON" : "Glass: OFF");
        styleChip(liquidGlassToggleChip, glass ? activeTheme.accentGlow : activeTheme.primaryGlow, glass);
        styleChip(settingsChip, activeTheme.secondaryGlow, glass);

        // Drawer panel surface
        if (drawerPanel != null) {
            if (glass) {
                drawerPanel.setBackgroundColor(Color.argb(135, 8, 12, 26));
            } else {
                drawerPanel.setBackgroundColor(Color.argb(242, 3, 4, 8));
            }
        }
        if (drawerSearchInput != null) {
            GradientDrawable sBg = new GradientDrawable();
            sBg.setCornerRadius(dp(22));
            sBg.setColor(glass ? Color.argb(72, 255, 255, 255) : Color.argb(210, 16, 19, 30));
            sBg.setStroke(dp(1.4f), glass ? Color.argb(165, 255, 255, 255) : activeTheme.primaryGlow);
            drawerSearchInput.setBackground(sBg);
        }
        updateTabStyles();

        rebuildDockOrbs();
        homeAdapter.notifyDataSetChanged();
        drawerAdapter.notifyDataSetChanged();
    }

    private void styleChip(TextView chip, int borderColor, boolean glass) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(18));
        if (glass) {
            gd.setColor(Color.argb(65, 255, 255, 255));
            gd.setStroke(dp(1.2f), Color.argb(190, Color.red(borderColor), Color.green(borderColor), Color.blue(borderColor)));
        } else {
            gd.setColor(Color.argb(190, 14, 16, 28));
            gd.setStroke(dp(1.3f), borderColor);
        }
        chip.setBackground(gd);
    }

    private void loadApps() {
        repo.loadAppsAsync((loadedAll, loadedDock) -> {
            allApps = loadedAll;
            dockApps = loadedDock;
            // Home grid contains ALL apps (photo priority apps first, blank boxes auto-filled with rest!)
            homeApps = new ArrayList<>(loadedAll);
            homeAdapter.notifyDataSetChanged();
            rebuildDockOrbs();
            filterDrawerApps();
        });
    }

    private void filterDrawerApps() {
        String q = drawerSearchInput != null ? drawerSearchInput.getText().toString().trim().toLowerCase(Locale.US) : "";
        filteredDrawerApps.clear();
        for (AppItem item : allApps) {
            if (drawerFilterMode == 1 && item.isSystemApp) continue;
            if (drawerFilterMode == 2 && !item.isSystemApp) continue;
            if (!q.isEmpty() && !item.label.toLowerCase(Locale.US).contains(q)
                    && !item.packageName.toLowerCase(Locale.US).contains(q)) {
                continue;
            }
            filteredDrawerApps.add(item);
        }
        if (drawerAdapter != null) drawerAdapter.notifyDataSetChanged();
    }

    private void rebuildDockOrbs() {
        if (dockBar == null) return;
        dockBar.removeAllViews();
        dockOrbs.clear();

        int iconStyle = prefs.getIconStyle();
        boolean glass = prefs.isLiquidGlass();
        boolean fx = prefs.isLightEffectsEnabled();
        int orbSz = dp(56);
        int iconPx = dp(48);

        for (int i = 0; i < dockApps.size(); i++) {
            final AppItem item = dockApps.get(i);
            NeonCircleOrbView orb = new NeonCircleOrbView(this);
            Bitmap bmp = item.isSpecialDrawer() ? null : repo.getStyledIcon(item, iconStyle, activeTheme, iconPx);
            orb.bind(item, bmp, activeTheme, glass, fx, false, true, currentPhaseDeg + i * 42f);
            orb.setOnClickListener(v -> {
                if (item.isSpecialDrawer()) {
                    openDrawer();
                } else {
                    launchWithAnim(item, v);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, orbSz, 1f);
            lp.gravity = Gravity.CENTER_VERTICAL;
            dockBar.addView(orb, lp);
            dockOrbs.add(orb);
        }
    }

    private void launchWithAnim(AppItem item, View view) {
        if (view != null) {
            view.animate().scaleX(1.12f).scaleY(1.12f).setDuration(90)
                .withEndAction(() -> view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
        }
        if (!repo.launchApp(this, item)) {
            Toast.makeText(this, "Could not open " + item.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void bounceSticker(View v) {
        v.animate().scaleX(1.14f).scaleY(1.14f).setDuration(140)
            .setInterpolator(new OvershootInterpolator())
            .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(220).start()).start();
    }

    private void openDrawer() {
        if (drawerOpen) return;
        drawerOpen = true;
        filterDrawerApps();
        drawerOverlay.setVisibility(View.VISIBLE);
        drawerOverlay.setTranslationY(dp(60));
        drawerOverlay.animate().alpha(1f).translationY(0f).setDuration(240)
            .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        drawerOverlay.animate().alpha(0f).translationY(dp(60)).setDuration(200)
            .withEndAction(() -> drawerOverlay.setVisibility(View.GONE)).start();
    }

    private void showAppOptionsDialog(final AppItem item) {
        if (item == null || item.isSpecialDrawer()) return;
        String[] options = item.isSystemApp
            ? new String[]{"Open App", "App Info"}
            : new String[]{"Open App", "App Info", "Uninstall"};
        new AlertDialog.Builder(this)
            .setTitle(item.label)
            .setItems(options, (dialog, which) -> {
                if (which == 0) {
                    repo.launchApp(this, item);
                } else if (which == 1) {
                    try {
                        Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        info.setData(Uri.parse("package:" + item.packageName));
                        startActivity(info);
                    } catch (Throwable ignored) {}
                } else if (which == 2) {
                    try {
                        Intent del = new Intent(Intent.ACTION_DELETE);
                        del.setData(Uri.parse("package:" + item.packageName));
                        startActivity(del);
                    } catch (Throwable ignored) {}
                }
            }).show();
    }

    private void openSettingsDialog() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(18));

        boolean glass = prefs.isLiquidGlass();
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(22));
        bg.setColor(glass ? Color.argb(210, 12, 16, 36) : Color.parseColor("#0E101C"));
        bg.setStroke(dp(1.6f), activeTheme.primaryGlow);
        box.setBackground(bg);

        TextView heading = new TextView(this);
        heading.setText("Nischay & Vaishnavi Settings");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(18f);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(heading);

        NVApplication app = NVApplication.getInstance();
        TextView ramBadge = new TextView(this);
        ramBadge.setText("Universal 32/64-bit • " + (app != null ? app.getRamProfileLabel() : "Auto Smooth"));
        ramBadge.setTextColor(activeTheme.accentGlow);
        ramBadge.setTextSize(11.5f);
        ramBadge.setPadding(0, dp(3), 0, dp(14));
        box.addView(ramBadge);

        // 1. Liquid Glass Transparent UI Toggle
        Switch swGlass = addSwitch(box, "Liquid Glass Transparent UI", prefs.isLiquidGlass(), (buttonView, isChecked) -> {
            prefs.setLiquidGlass(isChecked);
            applyThemeAndGlassMode(true);
        });

        // 2. Light Effects Toggle
        addSwitch(box, "Neon Light & Particle Effects", prefs.isLightEffectsEnabled(), (buttonView, isChecked) -> {
            prefs.setLightEffectsEnabled(isChecked);
            applyThemeAndGlassMode(false);
        });

        // 3. Show App Labels Toggle
        addSwitch(box, "Show App Names Under Icons", prefs.isShowLabels(), (buttonView, isChecked) -> {
            prefs.setShowLabels(isChecked);
            applyThemeAndGlassMode(false);
        });

        // 4. Theme Selector
        box.addView(makeSectionLabel("Neon Theme"));
        for (final ThemeConfig tc : ThemeConfig.THEMES) {
            TextView row = makeOptionButton(tc.name, prefs.getThemeId() == tc.id, tc.primaryGlow);
            row.setOnClickListener(v -> {
                prefs.setThemeId(tc.id);
                applyThemeAndGlassMode(true);
                Toast.makeText(this, "Theme: " + tc.name, Toast.LENGTH_SHORT).show();
            });
            box.addView(row);
        }

        // 5. Icon Style Selector
        box.addView(makeSectionLabel("Icon Look"));
        String[] styles = new String[]{
            "Obsidian Mono (Photo Match)",
            "Neon Glowing Outline",
            "Original Color Gloss",
            "Liquid Crystal Orbs"
        };
        for (int i = 0; i < styles.length; i++) {
            final int styleId = i;
            TextView row = makeOptionButton(styles[i], prefs.getIconStyle() == i, activeTheme.secondaryGlow);
            row.setOnClickListener(v -> {
                prefs.setIconStyle(styleId);
                applyThemeAndGlassMode(true);
                Toast.makeText(this, "Icons updated!", Toast.LENGTH_SHORT).show();
            });
            box.addView(row);
        }

        // 6. RAM / Performance Mode
        box.addView(makeSectionLabel("Performance Mode (Lag Fix)"));
        String[] perfModes = new String[]{"Auto (Recommended)", "Ultra Smooth 60fps", "Balanced", "2GB RAM Eco Saver"};
        for (int i = 0; i < perfModes.length; i++) {
            final int modeId = i;
            TextView row = makeOptionButton(perfModes[i], prefs.getAnimMode() == i, activeTheme.accentGlow);
            row.setOnClickListener(v -> {
                prefs.setAnimMode(modeId);
                backdropView.applyConfig();
                Toast.makeText(this, "Mode: " + perfModes[modeId], Toast.LENGTH_SHORT).show();
            });
            box.addView(row);
        }

        // 7. Set as Default Home Launcher Button
        TextView defaultBtn = new TextView(this);
        defaultBtn.setText("Set as Default Home Launcher");
        defaultBtn.setTextColor(Color.WHITE);
        defaultBtn.setTextSize(13.5f);
        defaultBtn.setTypeface(Typeface.DEFAULT_BOLD);
        defaultBtn.setGravity(Gravity.CENTER);
        defaultBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(dp(16));
        btnBg.setColor(activeTheme.primaryGlow);
        defaultBtn.setBackground(btnBg);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.topMargin = dp(14);
        defaultBtn.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_HOME_SETTINGS);
                startActivity(i);
            } catch (Throwable t) {
                try {
                    Intent h = new Intent(Intent.ACTION_MAIN);
                    h.addCategory(Intent.CATEGORY_HOME);
                    h.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(h);
                } catch (Throwable ignored) {}
            }
        });
        box.addView(defaultBtn, btnLp);

        sv.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(sv).create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        swGlass.setOnLongClickListener(v -> { dialog.dismiss(); return true; });
        dialog.show();
    }

    private Switch addSwitch(LinearLayout parent, String label, boolean checked,
                             android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13.5f);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        parent.addView(row);
        return sw;
    }

    private TextView makeSectionLabel(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(activeTheme.accentGlow);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(12), 0, dp(6));
        return tv;
    }

    private TextView makeOptionButton(String label, boolean selected, int accent) {
        TextView tv = new TextView(this);
        tv.setText((selected ? "●  " : "○  ") + label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13f);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(12));
        gd.setColor(selected ? Color.argb(90, Color.red(accent), Color.green(accent), Color.blue(accent)) : Color.argb(55, 255, 255, 255));
        gd.setStroke(dp(1), selected ? accent : Color.argb(40, 255, 255, 255));
        tv.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(5);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void playEntranceAnimation() {
        bunnyFrame.setScaleX(0.4f);
        bunnyFrame.setScaleY(0.4f);
        bunnyFrame.setAlpha(0f);
        coupleFrame.setScaleX(0.4f);
        coupleFrame.setScaleY(0.4f);
        coupleFrame.setAlpha(0f);
        dockBar.setTranslationY(dp(90));
        dockBar.setAlpha(0f);
        stickerLeft.setAlpha(0f);
        stickerCenter.setAlpha(0f);
        stickerRight.setAlpha(0f);

        OvershootInterpolator ov = new OvershootInterpolator(1.1f);
        bunnyFrame.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(550).setInterpolator(ov).start();
        coupleFrame.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(90).setDuration(580).setInterpolator(ov).start();
        dockBar.animate().translationY(0f).alpha(1f).setStartDelay(220).setDuration(480).setInterpolator(new DecelerateInterpolator()).start();
        stickerLeft.animate().alpha(1f).setStartDelay(320).setDuration(450).start();
        stickerCenter.animate().alpha(1f).setStartDelay(380).setDuration(450).start();
        stickerRight.animate().alpha(1f).setStartDelay(440).setDuration(450).start();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gestureDetector != null) gestureDetector.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            closeDrawer();
        }
        // As a Home Launcher, back button on home screen stays gracefully on home.
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        backdropView.startAnim();
        animHandler.removeCallbacks(sharedAnimTick);
        animHandler.post(sharedAnimTick);
    }

    @Override
    protected void onPause() {
        isResumed = false;
        backdropView.stopAnim();
        animHandler.removeCallbacks(sharedAnimTick);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(packageReceiver);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private void registerPackageReceiver() {
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_PACKAGE_ADDED);
            f.addAction(Intent.ACTION_PACKAGE_REMOVED);
            f.addAction(Intent.ACTION_PACKAGE_REPLACED);
            f.addDataScheme("package");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(packageReceiver, f, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(packageReceiver, f);
            }
        } catch (Throwable ignored) {}
    }

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int getNavBarHeight() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(16);
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private class OrbGridAdapter extends BaseAdapter {
        private final boolean isHomeGrid;

        OrbGridAdapter(boolean isHomeGrid) {
            this.isHomeGrid = isHomeGrid;
        }

        @Override
        public int getCount() {
            return isHomeGrid ? homeApps.size() : filteredDrawerApps.size();
        }

        @Override
        public Object getItem(int position) {
            return isHomeGrid ? homeApps.get(position) : filteredDrawerApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            NeonCircleOrbView orb;
            int cellHeight = dp(isHomeGrid ? (prefs.isShowLabels() ? 94 : 80) : 96);
            if (convertView instanceof NeonCircleOrbView) {
                orb = (NeonCircleOrbView) convertView;
                ViewGroup.LayoutParams existing = orb.getLayoutParams();
                if (existing != null && existing.height != cellHeight) {
                    existing.height = cellHeight;
                    orb.setLayoutParams(existing);
                }
            } else {
                orb = new NeonCircleOrbView(MainActivity.this);
                orb.setLayoutParams(new GridView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, cellHeight));
            }
            AppItem item = (AppItem) getItem(position);
            int iconStyle = prefs.getIconStyle();
            boolean showLbl = !isHomeGrid || prefs.isShowLabels();
            Bitmap bmp = repo.getStyledIcon(item, iconStyle, activeTheme, dp(52));
            // Give signature photo glow intensity across every single orb!
            boolean strongGlow = !isHomeGrid || (position % 3 == 0 || position == 6 || position == 7 || position == 8);
            orb.bind(item, bmp, activeTheme, prefs.isLiquidGlass(), prefs.isLightEffectsEnabled(),
                showLbl, strongGlow, currentPhaseDeg + position * 26f);
            return orb;
        }
    }
}
