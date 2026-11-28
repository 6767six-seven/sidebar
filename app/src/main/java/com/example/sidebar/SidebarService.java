package com.example.sidebar;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public class SidebarService extends Service {
    private WindowManager wm;
    private View handleView, panelView;
    private View handleBar;
    private WindowManager.LayoutParams handleParams, panelParams;
    private boolean isPanelOpen = false;
    private float dp;

    private int handleWidthDp, handleHeightDp, touchWidthDp;
    private int favCardWidthDp, favCardHeightDp;
    private int allCardWidthDp, allCardHeightDp;
    private int allCardColumns, cardSpacingDp;
    private String bgColorStr;

    private boolean isOnLeftEdge = true;

    private RecyclerView rvFavorites, rvAllApps;
    private AppAdapter favAdapter, allAdapter;
    private EditText etSearch;
    private ImageView btnCloseFav, btnCloseAll;
    private LinearLayout panelRoot, layoutFav, layoutAll;
    private View cardSpacingView;
    private TextView tvFavTitle;

    private boolean isAppsLoaded = false;
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    private List<AppInfo> allAppsList = new ArrayList<>();
    private List<String> allFavPkgs = new ArrayList<>();
    private SharedPreferences sp;
    private SharedPreferences.OnSharedPreferenceChangeListener prefListener;

    @Override
    protected void attachBaseContext(Context newBase) {
        SharedPreferences sp = newBase.getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        String lang = sp.getString("app_language", "zh");
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration();
        config.setLocale(locale);
        super.attachBaseContext(newBase.createConfigurationContext(config));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        dp = getResources().getDisplayMetrics().density;
        sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        
        loadSettings();
        startForegroundSafely();
        createHandle();
        createPanel();

        new Thread(() -> {
            allAppsList = loadLaunchableApps();
            mainHandler.post(() -> {
                isAppsLoaded = true;
                if (rvAllApps != null && allAdapter != null) {
                    refreshLists();
                }
            });
        }).start();

        prefListener = (sharedPreferences, key) -> {
            loadSettings();
            applySettingsToViews();
            if ("hidden_apps".equals(key) || "sidebar_ui_style".equals(key)) {
                refreshLists();
            }
            if ("app_language".equals(key)) {
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    Intent intent = new Intent(this, SidebarService.class);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent);
                    } else {
                        startService(intent);
                    }
                    stopSelf();
                }, 300);
            }
        };
        sp.registerOnSharedPreferenceChangeListener(prefListener);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applySettingsToViews();
    }

    private void loadSettings() {
        handleWidthDp = sp.getInt("handle_width", 8);
        handleHeightDp = sp.getInt("handle_height", 120);
        touchWidthDp = Math.max(sp.getInt("touch_width", 20), handleWidthDp);
        favCardWidthDp = sp.getInt("fav_card_width", 72);
        favCardHeightDp = sp.getInt("fav_card_height", 400);
        allCardWidthDp = sp.getInt("all_card_width", 200);
        allCardHeightDp = sp.getInt("all_card_height", 400);
        allCardColumns = sp.getInt("all_card_columns", 2);
        cardSpacingDp = sp.getInt("card_spacing", 8);
        bgColorStr = sp.getString("bg_color", "#B31C1C1C");
    }

    private void applySettingsToViews() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;

        if (handleView != null) {
            handleParams.width = (int) (touchWidthDp * dp);
            handleParams.height = (int) (handleHeightDp * dp);
            
            FrameLayout.LayoutParams barLp = (FrameLayout.LayoutParams) handleBar.getLayoutParams();
            barLp.width = (int) (handleWidthDp * dp);
            if (isOnLeftEdge) {
                barLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            } else {
                barLp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
            }
            handleBar.setLayoutParams(barLp);

            if (!isOnLeftEdge) {
                handleParams.x = screenWidth - handleParams.width;
            }
            wm.updateViewLayout(handleView, handleParams);
        }

        if (panelView != null) {
            boolean hideFav = sp.getBoolean("hide_fav_card", false);
            boolean hideAll = sp.getBoolean("hide_all_card", false);
            String sidebarStyle = sp.getString("sidebar_ui_style", "auto");

            boolean isDarkMode;
            if (sidebarStyle.equals("m3")) {
                isDarkMode = false;
            } else if (sidebarStyle.equals("old")) {
                isDarkMode = true;
            } else {
                int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
                isDarkMode = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
            }

            int cardBgColor;
            int textColor;
            if (isDarkMode) {
                cardBgColor = Color.parseColor(bgColorStr);
                textColor = Color.WHITE;
            } else {
                cardBgColor = Color.parseColor("#CCFFFFFF");
                textColor = Color.parseColor("#1D1B20");
            }

            if (hideFav) {
                layoutFav.setVisibility(View.GONE);
                cardSpacingView.setVisibility(View.GONE);
                layoutAll.setVisibility(View.VISIBLE);
                btnCloseFav.setVisibility(View.GONE);
                btnCloseAll.setVisibility(View.VISIBLE);
                
                panelParams.width = Math.min((int) (allCardWidthDp * dp) + (int)(16 * dp), screenWidth - (int)(20 * dp));
                panelParams.height = Math.min((int) (allCardHeightDp * dp) + (int)(16 * dp), screenHeight - (int)(20 * dp));
            } else if (hideAll) {
                layoutFav.setVisibility(View.VISIBLE);
                layoutAll.setVisibility(View.GONE);
                cardSpacingView.setVisibility(View.GONE);
                btnCloseFav.setVisibility(View.VISIBLE);
                btnCloseAll.setVisibility(View.GONE);
                
                panelParams.width = Math.min((int) (favCardWidthDp * dp) + (int)(16 * dp), screenWidth - (int)(20 * dp));
                panelParams.height = Math.min((int) (favCardHeightDp * dp) + (int)(16 * dp), screenHeight - (int)(20 * dp));
            } else {
                layoutFav.setVisibility(View.VISIBLE);
                layoutAll.setVisibility(View.VISIBLE);
                cardSpacingView.setVisibility(View.VISIBLE);
                
                btnCloseFav.setVisibility(View.GONE); 
                btnCloseAll.setVisibility(View.VISIBLE);
                
                int expectWidth = (int) ((favCardWidthDp + allCardWidthDp + cardSpacingDp) * dp) + (int) (16 * dp);
                int expectHeight = (int) (Math.max(favCardHeightDp, allCardHeightDp) * dp) + (int) (16 * dp);
                panelParams.width = Math.min(expectWidth, screenWidth - (int)(20 * dp));
                panelParams.height = Math.min(expectHeight, screenHeight - (int)(20 * dp));
            }

            LinearLayout.LayoutParams favLp = (LinearLayout.LayoutParams) layoutFav.getLayoutParams();
            favLp.width = (int) (favCardWidthDp * dp);
            favLp.height = Math.min((int) (favCardHeightDp * dp), panelParams.height - (int) (16 * dp));
            layoutFav.setLayoutParams(favLp);

            LinearLayout.LayoutParams allLp = (LinearLayout.LayoutParams) layoutAll.getLayoutParams();
            allLp.width = (int) (allCardWidthDp * dp);
            allLp.height = Math.min((int) (allCardHeightDp * dp), panelParams.height - (int) (16 * dp));
            layoutAll.setLayoutParams(allLp);

            LinearLayout.LayoutParams spacingLp = (LinearLayout.LayoutParams) cardSpacingView.getLayoutParams();
            spacingLp.width = (int) (cardSpacingDp * dp);
            cardSpacingView.setLayoutParams(spacingLp);

            if (rvAllApps.getLayoutManager() instanceof GridLayoutManager) {
                ((GridLayoutManager) rvAllApps.getLayoutManager()).setSpanCount(allCardColumns);
            }

            try {
                GradientDrawable bgDrawable = new GradientDrawable();
                bgDrawable.setColor(cardBgColor);
                bgDrawable.setCornerRadius(16 * dp);
                int strokeColor = isDarkMode ? Color.parseColor("#22888888") : Color.parseColor("#88FFFFFF");
                bgDrawable.setStroke((int)(0.5f * dp), strokeColor);
                layoutFav.setBackground(bgDrawable);
                layoutAll.setBackground(bgDrawable);
                layoutFav.setClipToOutline(true);
                layoutAll.setClipToOutline(true);

                tvFavTitle.setTextColor(textColor);
                etSearch.setTextColor(textColor);
                
                if (isDarkMode) {
                    etSearch.setBackgroundResource(R.drawable.search_bg_dark);
                    etSearch.setHintTextColor(Color.parseColor("#99FFFFFF"));
                } else {
                    etSearch.setBackgroundResource(R.drawable.search_bg);
                    etSearch.setHintTextColor(Color.parseColor("#79747E"));
                }

                btnCloseFav.setImageTintList(android.content.res.ColorStateList.valueOf(textColor));
                btnCloseAll.setImageTintList(android.content.res.ColorStateList.valueOf(textColor));
                
                if (favAdapter != null) favAdapter.notifyDataSetChanged();
                if (allAdapter != null) allAdapter.notifyDataSetChanged();

            } catch (Exception ignored) {}

            if (!isPanelOpen) {
                panelParams.x = isOnLeftEdge ? -panelParams.width : panelParams.width;
            }
            wm.updateViewLayout(panelView, panelParams);
        }
    }

    private void startForegroundSafely() {
        String channelId = "sidebar_channel";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "Sidebar Service", NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, channelId);
        } else {
            builder = new Notification.Builder(this);
        }

        Intent intent = new Intent(this, MainActivity.class);
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, intent, flags);

        builder.setSmallIcon(R.drawable.ic_sidebar_app)
               .setContentTitle(getString(R.string.sidebar_running))
               .setContentText(getString(R.string.sidebar_running_desc))
               .setContentIntent(pendingIntent)
               .setPriority(Notification.PRIORITY_LOW);

        startForeground(1, builder.build());
    }

    private void createHandle() {
        handleView = LayoutInflater.from(this).inflate(R.layout.handle_floating, null);
        handleBar = handleView.findViewById(R.id.handle_bar);
        
        handleParams = new WindowManager.LayoutParams(
                (int) (touchWidthDp * dp), (int) (handleHeightDp * dp),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        handleParams.gravity = Gravity.TOP | Gravity.START;
        
        isOnLeftEdge = sp.getBoolean("handle_is_left", true);
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        
        handleParams.x = isOnLeftEdge ? 0 : screenWidth - handleParams.width;
        int defaultY = screenHeight / 2 - (handleParams.height / 2);
        handleParams.y = sp.getInt("handle_y", defaultY);

        handleView.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            private boolean isDragging = false;
            private boolean isSwiping = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = handleParams.x; 
                        initialY = handleParams.y;
                        initialTouchX = event.getRawX(); 
                        initialTouchY = event.getRawY();
                        isDragging = false;
                        isSwiping = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - initialTouchX);
                        int dy = (int) (event.getRawY() - initialTouchY);
                        
                        if (!isSwiping && !isDragging) {
                            boolean swipeToOpen = (isOnLeftEdge && dx > 20) || (!isOnLeftEdge && dx < -20);
                            if (swipeToOpen) {
                                isSwiping = true;
                                handleView.animate().alpha(0f).setDuration(100).start(); 
                                preparePanelForSwipe(); 
                            } else {
                                boolean shouldDrag = Math.abs(dy) > 15 || 
                                                     (isOnLeftEdge && dx < -15) || 
                                                     (!isOnLeftEdge && dx > 15);
                                if (shouldDrag) {
                                    isDragging = true;
                                }
                            }
                        }
                        
                        if (isSwiping) {
                            if (isOnLeftEdge) {
                                float trans = -panelParams.width + dx;
                                trans = Math.max(-panelParams.width, Math.min(0, trans));
                                panelView.setTranslationX(trans);
                            } else {
                                float trans = panelParams.width + dx;
                                trans = Math.min(panelParams.width, Math.max(0, trans));
                                panelView.setTranslationX(trans);
                            }
                            return true;
                        }

                        if (isDragging) {
                            handleParams.x = initialX + dx; 
                            handleParams.y = initialY + dy;
                            wm.updateViewLayout(handleView, handleParams);
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (isSwiping) {
                            float threshold = panelParams.width / 2f;
                            if (isOnLeftEdge) {
                                if (panelView.getTranslationX() > -threshold) {
                                    panelView.animate().translationX(0).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
                                    isPanelOpen = true;
                                } else {
                                    handleView.animate().alpha(1f).setDuration(100).start(); 
                                    panelView.animate().translationX(-panelParams.width).setDuration(200).setInterpolator(new DecelerateInterpolator())
                                        .setListener(new AnimatorListenerAdapter() {
                                            @Override
                                            public void onAnimationEnd(Animator animation) {
                                                panelView.setVisibility(View.GONE);
                                                panelParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                                                wm.updateViewLayout(panelView, panelParams);
                                                panelView.animate().setListener(null);
                                            }
                                        }).start();
                                }
                            } else {
                                if (panelView.getTranslationX() < threshold) {
                                    panelView.animate().translationX(0).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
                                    isPanelOpen = true;
                                } else {
                                    handleView.animate().alpha(1f).setDuration(100).start();
                                    panelView.animate().translationX(panelParams.width).setDuration(200).setInterpolator(new DecelerateInterpolator())
                                        .setListener(new AnimatorListenerAdapter() {
                                            @Override
                                            public void onAnimationEnd(Animator animation) {
                                                panelView.setVisibility(View.GONE);
                                                panelParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                                                wm.updateViewLayout(panelView, panelParams);
                                                panelView.animate().setListener(null);
                                            }
                                        }).start();
                                }
                            }
                            isSwiping = false;
                        } else if (!isDragging) {
                            openPanel();
                        } else {
                            if (handleParams.x < screenWidth / 2) {
                                handleParams.x = 0; isOnLeftEdge = true;
                            } else {
                                handleParams.x = screenWidth - handleParams.width; isOnLeftEdge = false;
                            }
                            int maxY = screenHeight - handleParams.height;
                            if (handleParams.y < 0) handleParams.y = 0;
                            if (handleParams.y > maxY) handleParams.y = maxY;
                            wm.updateViewLayout(handleView, handleParams);
                            
                            sp.edit()
                                .putInt("handle_y", handleParams.y)
                                .putBoolean("handle_is_left", isOnLeftEdge)
                                .apply();

                            FrameLayout.LayoutParams barLp = (FrameLayout.LayoutParams) handleBar.getLayoutParams();
                            barLp.gravity = isOnLeftEdge ? (Gravity.CENTER_VERTICAL | Gravity.START) : (Gravity.CENTER_VERTICAL | Gravity.END);
                            handleBar.setLayoutParams(barLp);
                        }
                        return true;
                }
                return false;
            }
        });
        wm.addView(handleView, handleParams);
        
        FrameLayout.LayoutParams barLp = (FrameLayout.LayoutParams) handleBar.getLayoutParams();
        barLp.gravity = isOnLeftEdge ? (Gravity.CENTER_VERTICAL | Gravity.START) : (Gravity.CENTER_VERTICAL | Gravity.END);
        handleBar.setLayoutParams(barLp);
    }

    private void preparePanelForSwipe() {
        applySettingsToViews();
        panelView.setVisibility(View.VISIBLE);
        
        int spacingPx = (int) (cardSpacingDp * dp);
        int favPx = (int) (favCardWidthDp * dp);
        int allPx = (int) (allCardWidthDp * dp);
        
        boolean hideFav = sp.getBoolean("hide_fav_card", false);
        boolean hideAll = sp.getBoolean("hide_all_card", false);

        if (hideFav) {
            layoutAll.setTranslationX(0);
        } else if (hideAll) {
            layoutFav.setTranslationX(0);
        } else {
            if (isOnLeftEdge) {
                layoutFav.setTranslationX(0);
                layoutAll.setTranslationX(0);
            } else {
                layoutFav.setTranslationX(allPx + spacingPx);
                layoutAll.setTranslationX(-(favPx + spacingPx));
            }
        }

        if (isOnLeftEdge) {
            panelParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        } else {
            panelParams.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        }
        
        panelParams.x = 0; 
        panelParams.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                panelParams.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                panelParams.setBlurBehindRadius(20);
            } catch (Exception ignored) {}
        }
        wm.updateViewLayout(panelView, panelParams);
        
        panelView.setTranslationX(isOnLeftEdge ? -panelParams.width : panelParams.width);
    }

    private void createPanel() {
        panelView = LayoutInflater.from(this).inflate(R.layout.sidebar_panel, null);
        
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        int expectWidth = (int) ((favCardWidthDp + allCardWidthDp + cardSpacingDp) * dp) + (int) (16 * dp);
        int totalWidth = Math.min(expectWidth, screenWidth - (int)(20 * dp));
        int maxHeight = Math.min((int) (Math.max(favCardHeightDp, allCardHeightDp) * dp) + (int) (16 * dp), screenHeight - (int)(20 * dp));

        panelParams = new WindowManager.LayoutParams(
                totalWidth, maxHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
        );
        panelParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START; 
        panelParams.x = -totalWidth;
        panelView.setVisibility(View.GONE);
        wm.addView(panelView, panelParams);

        panelRoot = panelView.findViewById(R.id.panelRoot);
        layoutFav = panelView.findViewById(R.id.layoutFav);
        layoutAll = panelView.findViewById(R.id.layoutAll);
        tvFavTitle = panelView.findViewById(R.id.tvFavTitle);
        rvFavorites = panelView.findViewById(R.id.rvFavorites);
        rvAllApps = panelView.findViewById(R.id.rvAllApps);
        etSearch = panelView.findViewById(R.id.etSearch);
        cardSpacingView = panelView.findViewById(R.id.cardSpacing);
        
        btnCloseFav = panelView.findViewById(R.id.btnCloseFav);
        btnCloseAll = panelView.findViewById(R.id.btnCloseAll);

        rvFavorites.setLayoutManager(new LinearLayoutManager(this));
        rvAllApps.setLayoutManager(new GridLayoutManager(this, allCardColumns));

        btnCloseFav.setOnClickListener(v -> closePanel());
        btnCloseAll.setOnClickListener(v -> closePanel());

        ItemTouchHelper.SimpleCallback touchCallback = new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                favAdapter.moveItem(vh.getAdapterPosition(), target.getAdapterPosition());
                return true;
            }
            @Override public boolean isLongPressDragEnabled() { return true; }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {}
            @Override public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                List<String> newFavs = new ArrayList<>();
                for (AppInfo app : favAdapter.getItems()) newFavs.add(app.packageName);
                FavoriteStore.save(SidebarService.this, newFavs);
                allFavPkgs = newFavs;
            }
        };
        new ItemTouchHelper(touchCallback).attachToRecyclerView(rvFavorites);

        favAdapter = new AppAdapter(new ArrayList<>(), this::launchApp, null);
        rvFavorites.setAdapter(favAdapter);

        allAdapter = new AppAdapter(new ArrayList<>(), this::launchApp, app -> {
            boolean isFav = FavoriteStore.load(this).contains(app.packageName);
            FavoriteStore.toggle(this, app.packageName);
            refreshLists();
            if (isFav) {
                showToast("已从常用移除：" + app.label);
            } else {
                showToast("已添加至常用：" + app.label);
            }
        });
        rvAllApps.setAdapter(allAdapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { filterAllApps(s.toString()); }
        });

        if (isAppsLoaded) {
            refreshLists();
        }
        applySettingsToViews();
    }

    private void refreshLists() {
        if (!isAppsLoaded) return;
        
        String hiddenStr = sp.getString("hidden_apps", "");
        HashSet<String> hiddenPkgs = new HashSet<>();
        if (!hiddenStr.isEmpty()) {
            hiddenPkgs.addAll(Arrays.asList(hiddenStr.split(",")));
        }

        allFavPkgs = FavoriteStore.load(this);
        List<AppInfo> currentFavList = new ArrayList<>();
        for (AppInfo app : allAppsList) {
            if (hiddenPkgs.contains(app.packageName)) continue;
            
            if (allFavPkgs.contains(app.packageName)) {
                currentFavList.add(app);
            }
        }
        Collections.sort(currentFavList, (a, b) -> allFavPkgs.indexOf(a.packageName) - allFavPkgs.indexOf(b.packageName));
        favAdapter.submit(currentFavList);
        filterAllApps(etSearch.getText().toString());
    }

    private void filterAllApps(String query) {
        if (!isAppsLoaded) return;
        
        String hiddenStr = sp.getString("hidden_apps", "");
        HashSet<String> hiddenPkgs = new HashSet<>();
        if (!hiddenStr.isEmpty()) {
            hiddenPkgs.addAll(Arrays.asList(hiddenStr.split(",")));
        }

        String lowerQuery = query.toLowerCase().trim();
        List<AppInfo> filteredAll = new ArrayList<>();
        for (AppInfo app : allAppsList) {
            if (hiddenPkgs.contains(app.packageName)) continue;

            if (lowerQuery.isEmpty() || app.label.toLowerCase().contains(lowerQuery) || app.packageName.contains(lowerQuery)) {
                filteredAll.add(app);
            }
        }
        allAdapter.submit(filteredAll);
    }

    private void openPanel() {
        if (isPanelOpen) return;
        isPanelOpen = true;
        handleView.animate().alpha(0f).setDuration(150).start();
        preparePanelForSwipe(); 
        panelView.animate()
                .translationX(0)
                .setDuration(250)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void closePanel() {
        if (!isPanelOpen) return;
        isPanelOpen = false;
        
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(panelView.getWindowToken(), 0);

        float endTrans = isOnLeftEdge ? -panelParams.width : panelParams.width;
        panelView.animate()
                .translationX(endTrans)
                .setDuration(250)
                .setInterpolator(new DecelerateInterpolator())
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        panelView.setVisibility(View.GONE);
                        panelParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                        wm.updateViewLayout(panelView, panelParams);
                        panelView.animate().setListener(null);
                        
                        handleView.animate().alpha(1f).setDuration(150).start();
                    }
                }).start();
    }

    private void launchApp(AppInfo app) {
        if (isPanelOpen) closePanel();
        etSearch.setText("");
        
        int launchMode = sp.getInt("launch_mode", 2); 
        
        new Thread(() -> {
            if (!ShizukuShellHelper.isAvailable()) { 
                showToast("Shizuku 未运行"); 
                return; 
            }
            
            if (launchMode == 0) {
                String res = ShizukuShellHelper.launchFullscreen(SidebarService.this, app.packageName);
                if (res != null) showToast("全屏启动失败:\n" + res);
                
            } else if (launchMode == 1) {
                String res = ShizukuShellHelper.launchDefaultFreeform(SidebarService.this, app.packageName);
                if (res != null) showToast("默认小窗启动失败:\n" + res);
                
            } else {
                String result = ShizukuShellHelper.launchCustomFreeform(SidebarService.this, app.packageName);
                if (result != null) {
                    new Handler(Looper.getMainLooper()).post(() -> showFallbackDialog(app, result));
                }
            }
        }).start();
    }
    
    private void showFallbackDialog(AppInfo app, String errorMsg) {
        String style = sp.getString("sidebar_ui_style", "auto");
        boolean isDarkMode;
        if (style.equals("m3")) isDarkMode = false;
        else if (style.equals("old")) isDarkMode = true;
        else {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            isDarkMode = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this, isDarkMode ? 
                android.R.style.Theme_DeviceDefault_Dialog_Alert : 
                android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        
        builder.setTitle("小窗启动失败");
        builder.setMessage("当前应用不支持自定义大小的小窗。\n错误信息：" + errorMsg);
        
        builder.setPositiveButton("默认小窗", (dialog, which) -> {
            new Thread(() -> {
                String res = ShizukuShellHelper.launchDefaultFreeform(SidebarService.this, app.packageName);
                if (res != null) showToast("默认小窗也失败了\n" + res);
            }).start();
        });
        
        builder.setNeutralButton("全屏启动", (dialog, which) -> {
            new Thread(() -> {
                String res = ShizukuShellHelper.launchFullscreen(SidebarService.this, app.packageName);
                if (res != null) showToast("全屏启动失败\n" + res);
            }).start();
        });
        
        builder.setNegativeButton("取消", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        
        if (dialog.getWindow() != null) {
            dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            
            GradientDrawable bgDrawable = new GradientDrawable();
            // 强制使用浅色 M3 底色 #FEF7FF，或者深色模式的 #333333
            bgDrawable.setColor(isDarkMode ? Color.parseColor("#333333") : Color.parseColor("#FEF7FF"));
            bgDrawable.setCornerRadius(16 * dp);
            bgDrawable.setStroke((int) (1 * dp), Color.parseColor(isDarkMode ? "#555555" : "#CAC4D0"));
            dialog.getWindow().setBackgroundDrawable(bgDrawable);
            
            dialog.setOnShowListener(d -> {
                int titleId = getResources().getIdentifier("alertTitle", "id", "android");
                if (titleId > 0) {
                    TextView titleView = dialog.findViewById(titleId);
                    if (titleView != null) titleView.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
                }
                int textId = android.R.id.message;
                TextView textView = dialog.findViewById(textId);
                if (textView != null) textView.setTextColor(isDarkMode ? Color.LTGRAY : Color.DKGRAY);
                
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(isDarkMode ? Color.parseColor("#81C784") : Color.parseColor("#4CAF50"));
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(isDarkMode ? Color.parseColor("#81C784") : Color.parseColor("#4CAF50"));
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(isDarkMode ? Color.parseColor("#81C784") : Color.parseColor("#4CAF50"));
            });
        }
        
        dialog.show();
    }

    private void showToast(String msg) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
    }

    private List<AppInfo> loadLaunchableApps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<AppInfo> apps = new ArrayList<>();
        for (android.content.pm.ResolveInfo ri : pm.queryIntentActivities(intent, 0)) {
            apps.add(new AppInfo(ri.activityInfo.packageName, ri.loadLabel(pm).toString(), ri.loadIcon(pm)));
        }
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return apps;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (prefListener != null) sp.unregisterOnSharedPreferenceChangeListener(prefListener);
        if (handleView != null) wm.removeView(handleView);
        if (panelView != null) wm.removeView(panelView);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }
}