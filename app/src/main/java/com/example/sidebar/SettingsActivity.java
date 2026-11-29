package com.example.sidebar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Toast;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

public class SettingsActivity extends Activity {
    private SharedPreferences sp;
    private View previewWindow;
    private EditText etWindowWidth, etWindowHeight;
    private RadioGroup rgLaunchMode;
    private LinearLayout layoutCustomWindow;
    private android.widget.CheckBox cbHideRecentTask, cbHideFav, cbHideAll;
    private Button btnSelectHiddenApps, btnManageFav;

    private HashSet<String> tempHiddenApps = new HashSet<>();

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
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        
        // 完美解决键盘挤压布局导致的白屏和尖角 Bug
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);

        String uiStyle = sp.getString("ui_style", "auto");
        if (uiStyle.equals("m3")) setTheme(R.style.Theme_Sidebar_M3);
        else if (uiStyle.equals("old")) setTheme(R.style.Theme_Sidebar_Old);
        else setTheme(R.style.Theme_Sidebar_Auto);

        setContentView(R.layout.activity_settings);

        // 判断深浅色并给卡片上色
        boolean isDark;
        if (uiStyle.equals("m3")) {
            isDark = false; 
        } else if (uiStyle.equals("old")) {
            isDark = true; 
        } else {
            int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            isDark = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        }

        int cardBgColor = isDark ? Color.parseColor("#2B2930") : Color.parseColor("#F3EDF7");
        int[] cardIds = { R.id.card1, R.id.card2, R.id.card3, R.id.card4 };
        for (int id : cardIds) {
            MaterialCardView card = findViewById(id);
            if (card != null) {
                card.setCardBackgroundColor(cardBgColor);
            }
        }

        etWindowWidth = findViewById(R.id.etWindowWidth);
        etWindowHeight = findViewById(R.id.etWindowHeight);
        previewWindow = findViewById(R.id.previewWindow);
        rgLaunchMode = findViewById(R.id.rgLaunchMode);
        layoutCustomWindow = findViewById(R.id.layoutCustomWindow);
        cbHideRecentTask = findViewById(R.id.cbHideRecentTask);
        cbHideFav = findViewById(R.id.cbHideFav);
        cbHideAll = findViewById(R.id.cbHideAll);
        btnManageFav = findViewById(R.id.btnManageFav);
        btnSelectHiddenApps = findViewById(R.id.btnSelectHiddenApps);

        SeekBar seekTouchWidth = findViewById(R.id.seekTouchWidth);
        View previewTouch = findViewById(R.id.previewTouch);

        // 语言切换
        Button btnChangeLanguage = findViewById(R.id.btnChangeLanguage);
        if (btnChangeLanguage != null) {
            btnChangeLanguage.setOnClickListener(v -> {
                String currentLang = sp.getString("app_language", "zh");
                String[] langs = {"中文", "English"};
                int checkedItem = currentLang.equals("en") ? 1 : 0;
                new AlertDialog.Builder(this)
                    .setTitle(R.string.select_language)
                    .setSingleChoiceItems(langs, checkedItem, (dialog, which) -> {
                        sp.edit().putString("app_language", which == 1 ? "en" : "zh").apply();
                        dialog.dismiss();
                        recreate(); 
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            });
        }

        // 主界面风格切换
        Button btnChangeUIStyle = findViewById(R.id.btnChangeUIStyle);
        if (btnChangeUIStyle != null) {
            String currentStyleName = uiStyle.equals("m3") ? getString(R.string.style_m3) : uiStyle.equals("old") ? getString(R.string.style_old) : getString(R.string.style_auto);
            btnChangeUIStyle.setText(getString(R.string.setting_ui_style) + " (" + currentStyleName + ")");
            btnChangeUIStyle.setOnClickListener(v -> {
                String[] styles = { getString(R.string.style_auto), getString(R.string.style_old), getString(R.string.style_m3) };
                int checkedItem = uiStyle.equals("old") ? 1 : uiStyle.equals("m3") ? 2 : 0;
                new AlertDialog.Builder(this)
                    .setTitle(R.string.setting_ui_style)
                    .setSingleChoiceItems(styles, checkedItem, (dialog, which) -> {
                        String selectedStyle = which == 1 ? "old" : which == 2 ? "m3" : "auto";
                        sp.edit().putString("ui_style", selectedStyle).apply();
                        dialog.dismiss();
                        recreate();
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            });
        }

        // 侧边栏风格切换
        Button btnChangeSidebarStyle = findViewById(R.id.btnChangeSidebarStyle);
        if (btnChangeSidebarStyle != null) {
            String sidebarStyle = sp.getString("sidebar_ui_style", "auto");
            String currentStyleName = sidebarStyle.equals("m3") ? getString(R.string.style_sidebar_m3) : sidebarStyle.equals("old") ? getString(R.string.style_sidebar_old) : getString(R.string.style_sidebar_auto);
            btnChangeSidebarStyle.setText(getString(R.string.setting_sidebar_ui_style) + " (" + currentStyleName + ")");
            btnChangeSidebarStyle.setOnClickListener(v -> {
                String[] styles = { getString(R.string.style_sidebar_auto), getString(R.string.style_sidebar_old), getString(R.string.style_sidebar_m3) };
                int checkedItem = sidebarStyle.equals("old") ? 1 : sidebarStyle.equals("m3") ? 2 : 0;
                new AlertDialog.Builder(this)
                    .setTitle(R.string.setting_sidebar_ui_style)
                    .setSingleChoiceItems(styles, checkedItem, (dialog, which) -> {
                        String selectedStyle = which == 1 ? "old" : which == 2 ? "m3" : "auto";
                        sp.edit().putString("sidebar_ui_style", selectedStyle).apply();
                        dialog.dismiss();
                        recreate();
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
            });
        }

        // 赋值逻辑
        if (findViewById(R.id.etHandleWidth) != null) ((EditText) findViewById(R.id.etHandleWidth)).setText(String.valueOf(sp.getInt("handle_width", 8)));
        if (findViewById(R.id.etHandleHeight) != null) ((EditText) findViewById(R.id.etHandleHeight)).setText(String.valueOf(sp.getInt("handle_height", 120)));
        if (findViewById(R.id.etFavCardWidth) != null) ((EditText) findViewById(R.id.etFavCardWidth)).setText(String.valueOf(sp.getInt("fav_card_width", 72)));
        if (findViewById(R.id.etFavCardHeight) != null) ((EditText) findViewById(R.id.etFavCardHeight)).setText(String.valueOf(sp.getInt("fav_card_height", 400)));
        if (findViewById(R.id.etAllCardWidth) != null) ((EditText) findViewById(R.id.etAllCardWidth)).setText(String.valueOf(sp.getInt("all_card_width", 200)));
        if (findViewById(R.id.etAllCardHeight) != null) ((EditText) findViewById(R.id.etAllCardHeight)).setText(String.valueOf(sp.getInt("all_card_height", 400)));
        if (findViewById(R.id.etAllCardColumns) != null) ((EditText) findViewById(R.id.etAllCardColumns)).setText(String.valueOf(sp.getInt("all_card_columns", 2)));
        if (findViewById(R.id.etCardSpacing) != null) ((EditText) findViewById(R.id.etCardSpacing)).setText(String.valueOf(sp.getInt("card_spacing", 8)));
        if (findViewById(R.id.etBgColor) != null) ((EditText) findViewById(R.id.etBgColor)).setText(sp.getString("bg_color", "#B31C1C1C"));
        
        if (etWindowWidth != null) etWindowWidth.setText(String.valueOf(sp.getInt("window_width", 300)));
        if (etWindowHeight != null) etWindowHeight.setText(String.valueOf(sp.getInt("window_height", 450)));

        if (rgLaunchMode != null) {
            int launchMode = sp.getInt("launch_mode", 2);
            if (launchMode == 0) rgLaunchMode.check(R.id.rbFullscreen);
            else if (launchMode == 1) rgLaunchMode.check(R.id.rbDefaultWindow);
            else rgLaunchMode.check(R.id.rbCustomWindow);
            updateCustomWindowVisibility();
            rgLaunchMode.setOnCheckedChangeListener((group, checkedId) -> updateCustomWindowVisibility());
        }

        if (cbHideRecentTask != null) cbHideRecentTask.setChecked(sp.getBoolean("hide_recent_task", false));
        if (cbHideFav != null) cbHideFav.setChecked(sp.getBoolean("hide_fav_card", false));
        if (cbHideAll != null) cbHideAll.setChecked(sp.getBoolean("hide_all_card", false));

        if (cbHideFav != null && cbHideAll != null && btnManageFav != null) {
            cbHideFav.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) cbHideAll.setChecked(false);
                btnManageFav.setVisibility(cbHideAll.isChecked() ? View.VISIBLE : View.GONE);
            });
            cbHideAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) cbHideFav.setChecked(false);
                btnManageFav.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            });
            btnManageFav.setVisibility(cbHideAll.isChecked() ? View.VISIBLE : View.GONE);
        }

        String hiddenStr = sp.getString("hidden_apps", "");
        if (!hiddenStr.isEmpty()) {
            tempHiddenApps.addAll(Arrays.asList(hiddenStr.split(",")));
        }
        updateHiddenBtnText();

        if (btnSelectHiddenApps != null) btnSelectHiddenApps.setOnClickListener(v -> showAppSelectionDialog());
        if (btnManageFav != null) btnManageFav.setOnClickListener(v -> showManageFavDialog());

        Button btnOpenNotificationSettings = findViewById(R.id.btnOpenNotificationSettings);
        if (btnOpenNotificationSettings != null) {
            btnOpenNotificationSettings.setOnClickListener(v -> {
                Intent intent = new Intent();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                    intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                } else {
                    intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                }
                startActivity(intent);
            });
        }

        Button btnSystemSettings = findViewById(R.id.btnSystemSettings);
        if (btnSystemSettings != null) {
            btnSystemSettings.setOnClickListener(v -> {
                Toast.makeText(this, getString(R.string.setting_keep_alive), Toast.LENGTH_LONG).show();
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            });
        }

        if (seekTouchWidth != null) {
            int touchWidth = sp.getInt("touch_width", 20);
            seekTouchWidth.setProgress(touchWidth);
            updateTouchPreview(previewTouch, seekTouchWidth.getProgress());
            seekTouchWidth.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    updateTouchPreview(previewTouch, Math.max(progress, 8));
                }
                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }

        TextWatcher windowWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateWindowPreview(); }
        };
        if (etWindowWidth != null) etWindowWidth.addTextChangedListener(windowWatcher);
        if (etWindowHeight != null) etWindowHeight.addTextChangedListener(windowWatcher);
        updateWindowPreview();

        Button btnCancel = findViewById(R.id.btnCancel);
        if (btnCancel != null) btnCancel.setOnClickListener(v -> restartMainActivity());

        Button btnSave = findViewById(R.id.btnSave);
        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                try {
                    int selectedMode = 2;
                    if (rgLaunchMode != null && rgLaunchMode.getCheckedRadioButtonId() == R.id.rbFullscreen) selectedMode = 0;
                    else if (rgLaunchMode != null && rgLaunchMode.getCheckedRadioButtonId() == R.id.rbDefaultWindow) selectedMode = 1;

                    StringBuilder hiddenSb = new StringBuilder();
                    for (String pkg : tempHiddenApps) hiddenSb.append(pkg).append(",");
                    if (hiddenSb.length() > 0) hiddenSb.setLength(hiddenSb.length() - 1);

                    SharedPreferences.Editor editor = sp.edit();
                    if (findViewById(R.id.etHandleWidth) != null) editor.putInt("handle_width", getSafeInt((EditText) findViewById(R.id.etHandleWidth), 8));
                    if (findViewById(R.id.etHandleHeight) != null) editor.putInt("handle_height", getSafeInt((EditText) findViewById(R.id.etHandleHeight), 120));
                    if (seekTouchWidth != null) editor.putInt("touch_width", Math.max(seekTouchWidth.getProgress(), 8));
                    if (findViewById(R.id.etFavCardWidth) != null) editor.putInt("fav_card_width", getSafeInt((EditText) findViewById(R.id.etFavCardWidth), 72));
                    if (findViewById(R.id.etFavCardHeight) != null) editor.putInt("fav_card_height", getSafeInt((EditText) findViewById(R.id.etFavCardHeight), 400));
                    if (findViewById(R.id.etAllCardWidth) != null) editor.putInt("all_card_width", getSafeInt((EditText) findViewById(R.id.etAllCardWidth), 200));
                    if (findViewById(R.id.etAllCardHeight) != null) editor.putInt("all_card_height", getSafeInt((EditText) findViewById(R.id.etAllCardHeight), 400));
                    if (findViewById(R.id.etAllCardColumns) != null) editor.putInt("all_card_columns", getSafeInt((EditText) findViewById(R.id.etAllCardColumns), 2));
                    if (findViewById(R.id.etCardSpacing) != null) editor.putInt("card_spacing", getSafeInt((EditText) findViewById(R.id.etCardSpacing), 8));
                    if (findViewById(R.id.etBgColor) != null) editor.putString("bg_color", ((EditText) findViewById(R.id.etBgColor)).getText().toString().isEmpty() ? "#B31C1C1C" : ((EditText) findViewById(R.id.etBgColor)).getText().toString());
                    
                    editor.putInt("launch_mode", selectedMode);
                    if (etWindowWidth != null) editor.putInt("window_width", getSafeInt(etWindowWidth, 300));
                    if (etWindowHeight != null) editor.putInt("window_height", getSafeInt(etWindowHeight, 450));
                    if (cbHideRecentTask != null) editor.putBoolean("hide_recent_task", cbHideRecentTask.isChecked());
                    if (cbHideFav != null) editor.putBoolean("hide_fav_card", cbHideFav.isChecked());
                    if (cbHideAll != null) editor.putBoolean("hide_all_card", cbHideAll.isChecked());
                    editor.putString("hidden_apps", hiddenSb.toString());
                    editor.apply();

                    Toast.makeText(this, getString(R.string.setting_saved), Toast.LENGTH_SHORT).show();
                    restartMainActivity();
                } catch (Exception e) {
                    Toast.makeText(this, getString(R.string.setting_save_failed), Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 设置页横竖屏切换时直接重建，确保卡片颜色和布局不错乱
        recreate();
    }

    private void restartMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void updateHiddenBtnText() {
        if (btnSelectHiddenApps != null) {
            btnSelectHiddenApps.setText(getString(R.string.setting_select_hidden_btn, tempHiddenApps.size()));
        }
    }

    private void showAppSelectionDialog() {
        Toast.makeText(this, getString(R.string.loading), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolveInfos = pm.queryIntentActivities(intent, 0);
            List<AppInfo> allApps = new ArrayList<>();
            for (ResolveInfo ri : resolveInfos) {
                allApps.add(new AppInfo(ri.activityInfo.packageName, ri.loadLabel(pm).toString(), ri.loadIcon(pm)));
            }
            Collections.sort(allApps, (a, b) -> a.label.compareToIgnoreCase(b.label));

            runOnUiThread(() -> {
                String[] appNames = new String[allApps.size()];
                boolean[] checkedItems = new boolean[allApps.size()];
                for (int i = 0; i < allApps.size(); i++) {
                    appNames[i] = allApps.get(i).label;
                    checkedItems[i] = tempHiddenApps.contains(allApps.get(i).packageName);
                }

                new AlertDialog.Builder(this)
                        .setTitle(R.string.setting_select_hidden)
                        .setMultiChoiceItems(appNames, checkedItems, (dialog, which, isChecked) -> {
                            String pkg = allApps.get(which).packageName;
                            if (isChecked) tempHiddenApps.add(pkg);
                            else tempHiddenApps.remove(pkg);
                        })
                        .setPositiveButton(R.string.save, (dialog, which) -> updateHiddenBtnText())
                        .setNegativeButton(R.string.cancel, null)
                        .show();
            });
        }).start();
    }

    private void showManageFavDialog() {
        Toast.makeText(this, getString(R.string.loading), Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolveInfos = pm.queryIntentActivities(intent, 0);
            List<AppInfo> allApps = new ArrayList<>();
            for (ResolveInfo ri : resolveInfos) {
                allApps.add(new AppInfo(ri.activityInfo.packageName, ri.loadLabel(pm).toString(), ri.loadIcon(pm)));
            }
            Collections.sort(allApps, (a, b) -> a.label.compareToIgnoreCase(b.label));
            
            List<String> currentFavs = FavoriteStore.load(this);

            runOnUiThread(() -> {
                String[] appNames = new String[allApps.size()];
                boolean[] checkedItems = new boolean[allApps.size()];
                for (int i = 0; i < allApps.size(); i++) {
                    appNames[i] = allApps.get(i).label;
                    checkedItems[i] = currentFavs.contains(allApps.get(i).packageName);
                }

                new AlertDialog.Builder(this)
                        .setTitle(R.string.setting_manage_fav)
                        .setMultiChoiceItems(appNames, checkedItems, (dialog, which, isChecked) -> {
                            String pkg = allApps.get(which).packageName;
                            if (isChecked) {
                                if (!currentFavs.contains(pkg)) currentFavs.add(pkg);
                            } else {
                                currentFavs.remove(pkg);
                            }
                        })
                        .setPositiveButton(R.string.save, (dialog, which) -> {
                            FavoriteStore.save(SettingsActivity.this, currentFavs);
                            Toast.makeText(SettingsActivity.this, "常用应用已更新", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
            });
        }).start();
    }

    private void updateCustomWindowVisibility() {
        if (rgLaunchMode != null && layoutCustomWindow != null) {
            layoutCustomWindow.setVisibility(rgLaunchMode.getCheckedRadioButtonId() == R.id.rbCustomWindow ? View.VISIBLE : View.GONE);
        }
    }

    private void updateTouchPreview(View touchView, int touchWidthDp) {
        if (touchView == null) return;
        float dp = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams touchLp = (FrameLayout.LayoutParams) touchView.getLayoutParams();
        touchLp.width = (int) (touchWidthDp * dp);
        touchView.setLayoutParams(touchLp);
    }

    private void updateWindowPreview() {
        if (previewWindow == null || etWindowWidth == null || etWindowHeight == null) return;
        try {
            String wStr = etWindowWidth.getText().toString().trim();
            String hStr = etWindowHeight.getText().toString().trim();
            if (wStr.isEmpty() || hStr.isEmpty()) return;

            int w = Integer.parseInt(wStr);
            int h = Integer.parseInt(hStr);
            if (w <= 0 || h <= 0) return;

            float screenWidthDp = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
            float maxPreviewWidth = screenWidthDp * 0.7f;
            float maxPreviewHeight = 180f;
            
            float scaleW = maxPreviewWidth / w;
            float scaleH = maxPreviewHeight / h;
            float scale = Math.min(scaleW, scaleH); 

            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) previewWindow.getLayoutParams();
            lp.width = Math.max((int) (w * scale), 30);
            lp.height = Math.max((int) (h * scale), 30);
            previewWindow.setLayoutParams(lp);
        } catch (Exception e) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) previewWindow.getLayoutParams();
            lp.width = 100;
            lp.height = 150;
            previewWindow.setLayoutParams(lp);
        }
    }

    private int getSafeInt(EditText et, int defaultVal) {
        if (et == null) return defaultVal;
        try {
            String s = et.getText().toString().trim();
            return s.isEmpty() ? defaultVal : Integer.parseInt(s);
        } catch (Exception e) {
            return defaultVal;
        }
    }
}