package com.example.sidebar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.Toast;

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
    private CheckBox cbHideRecentTask, cbHideFav, cbHideAll;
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
        setContentView(R.layout.activity_settings);

        sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);

        EditText etHandleWidth = findViewById(R.id.etHandleWidth);
        EditText etHandleHeight = findViewById(R.id.etHandleHeight);
        EditText etFavCardWidth = findViewById(R.id.etFavCardWidth);
        EditText etFavCardHeight = findViewById(R.id.etFavCardHeight);
        EditText etAllCardWidth = findViewById(R.id.etAllCardWidth);
        EditText etAllCardHeight = findViewById(R.id.etAllCardHeight);
        EditText etAllCardColumns = findViewById(R.id.etAllCardColumns);
        EditText etCardSpacing = findViewById(R.id.etCardSpacing);
        EditText etBgColor = findViewById(R.id.etBgColor);
        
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

        findViewById(R.id.btnChangeLanguage).setOnClickListener(v -> {
            String currentLang = sp.getString("app_language", "zh");
            String[] langs = {"中文", "English"};
            int checkedItem = currentLang.equals("en") ? 1 : 0;
            
            new AlertDialog.Builder(this)
                .setTitle(R.string.select_language)
                .setSingleChoiceItems(langs, checkedItem, (dialog, which) -> {
                    String selectedLang = (which == 1) ? "en" : "zh";
                    sp.edit().putString("app_language", selectedLang).apply();
                    dialog.dismiss();
                    recreate(); 
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
        });

        etHandleWidth.setText(String.valueOf(sp.getInt("handle_width", 8)));
        etHandleHeight.setText(String.valueOf(sp.getInt("handle_height", 120)));
        etFavCardWidth.setText(String.valueOf(sp.getInt("fav_card_width", 72)));
        etFavCardHeight.setText(String.valueOf(sp.getInt("fav_card_height", 400)));
        etAllCardWidth.setText(String.valueOf(sp.getInt("all_card_width", 200)));
        etAllCardHeight.setText(String.valueOf(sp.getInt("all_card_height", 400)));
        etAllCardColumns.setText(String.valueOf(sp.getInt("all_card_columns", 2)));
        etCardSpacing.setText(String.valueOf(sp.getInt("card_spacing", 8)));
        etBgColor.setText(sp.getString("bg_color", "#B31C1C1C"));
        
        etWindowWidth.setText(String.valueOf(sp.getInt("window_width", 300)));
        etWindowHeight.setText(String.valueOf(sp.getInt("window_height", 450)));

        int launchMode = sp.getInt("launch_mode", 2);
        if (launchMode == 0) rgLaunchMode.check(R.id.rbFullscreen);
        else if (launchMode == 1) rgLaunchMode.check(R.id.rbDefaultWindow);
        else rgLaunchMode.check(R.id.rbCustomWindow);
        
        updateCustomWindowVisibility();
        rgLaunchMode.setOnCheckedChangeListener((group, checkedId) -> updateCustomWindowVisibility());

        cbHideRecentTask.setChecked(sp.getBoolean("hide_recent_task", false));
        cbHideFav.setChecked(sp.getBoolean("hide_fav_card", false));
        cbHideAll.setChecked(sp.getBoolean("hide_all_card", false));

        // 互斥逻辑
        cbHideFav.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) cbHideAll.setChecked(false);
            btnManageFav.setVisibility(cbHideAll.isChecked() ? View.VISIBLE : View.GONE);
        });
        cbHideAll.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) cbHideFav.setChecked(false);
            btnManageFav.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });
        btnManageFav.setVisibility(cbHideAll.isChecked() ? View.VISIBLE : View.GONE);

        String hiddenStr = sp.getString("hidden_apps", "");
        if (!hiddenStr.isEmpty()) {
            tempHiddenApps.addAll(Arrays.asList(hiddenStr.split(",")));
        }
        updateHiddenBtnText();

        btnSelectHiddenApps.setOnClickListener(v -> showAppSelectionDialog());
        btnManageFav.setOnClickListener(v -> showManageFavDialog());

        // 跳转系统通知设置
        findViewById(R.id.btnOpenNotificationSettings).setOnClickListener(v -> {
            Intent intent = new Intent();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                intent.setAction("android.settings.APP_NOTIFICATION_SETTINGS");
                intent.putExtra("app_package", getPackageName());
                intent.putExtra("app_uid", getApplicationInfo().uid);
            } else {
                intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + getPackageName()));
            }
            startActivity(intent);
        });

        findViewById(R.id.btnSystemSettings).setOnClickListener(v -> {
            Toast.makeText(this, getString(R.string.setting_keep_alive), Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        });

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

        TextWatcher windowWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateWindowPreview(); }
        };
        etWindowWidth.addTextChangedListener(windowWatcher);
        etWindowHeight.addTextChangedListener(windowWatcher);
        updateWindowPreview();

        findViewById(R.id.btnCancel).setOnClickListener(v -> restartMainActivity());

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            try {
                int selectedMode = 2;
                if (rgLaunchMode.getCheckedRadioButtonId() == R.id.rbFullscreen) selectedMode = 0;
                else if (rgLaunchMode.getCheckedRadioButtonId() == R.id.rbDefaultWindow) selectedMode = 1;

                StringBuilder hiddenSb = new StringBuilder();
                for (String pkg : tempHiddenApps) {
                    hiddenSb.append(pkg).append(",");
                }
                if (hiddenSb.length() > 0) hiddenSb.setLength(hiddenSb.length() - 1);

                sp.edit()
                    .putInt("handle_width", getSafeInt(etHandleWidth, 8))
                    .putInt("handle_height", getSafeInt(etHandleHeight, 120))
                    .putInt("touch_width", Math.max(seekTouchWidth.getProgress(), getSafeInt(etHandleWidth, 8)))
                    .putInt("fav_card_width", getSafeInt(etFavCardWidth, 72))
                    .putInt("fav_card_height", getSafeInt(etFavCardHeight, 400))
                    .putInt("all_card_width", getSafeInt(etAllCardWidth, 200))
                    .putInt("all_card_height", getSafeInt(etAllCardHeight, 400))
                    .putInt("all_card_columns", getSafeInt(etAllCardColumns, 2))
                    .putInt("card_spacing", getSafeInt(etCardSpacing, 8))
                    .putString("bg_color", etBgColor.getText().toString().isEmpty() ? "#B31C1C1C" : etBgColor.getText().toString())
                    .putInt("launch_mode", selectedMode)
                    .putInt("window_width", getSafeInt(etWindowWidth, 300))
                    .putInt("window_height", getSafeInt(etWindowHeight, 450))
                    .putBoolean("hide_recent_task", cbHideRecentTask.isChecked())
                    .putBoolean("hide_fav_card", cbHideFav.isChecked())
                    .putBoolean("hide_all_card", cbHideAll.isChecked())
                    .putString("hidden_apps", hiddenSb.toString())
                    .apply();

                Toast.makeText(this, getString(R.string.setting_saved), Toast.LENGTH_SHORT).show();
                restartMainActivity();
            } catch (Exception e) {
                Toast.makeText(this, getString(R.string.setting_save_failed), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void restartMainActivity() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    private void updateHiddenBtnText() {
        btnSelectHiddenApps.setText(getString(R.string.setting_select_hidden_btn, tempHiddenApps.size()));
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
        layoutCustomWindow.setVisibility(rgLaunchMode.getCheckedRadioButtonId() == R.id.rbCustomWindow ? View.VISIBLE : View.GONE);
    }

    private void updateTouchPreview(View touchView, int touchWidthDp) {
        float dp = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams touchLp = (FrameLayout.LayoutParams) touchView.getLayoutParams();
        touchLp.width = (int) (touchWidthDp * dp);
        touchView.setLayoutParams(touchLp);
    }

    private void updateWindowPreview() {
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
        try {
            String s = et.getText().toString().trim();
            return s.isEmpty() ? defaultVal : Integer.parseInt(s);
        } catch (Exception e) {
            return defaultVal;
        }
    }
}