package com.example.sidebar;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;
import java.util.Locale;

public class MainActivity extends Activity {
    private final int overlayRequestCode = 2001;
    private boolean isGoingToSettings = false;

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

        SharedPreferences sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        
        // 自动应用主题
        String style = sp.getString("ui_style", "auto");
        if (style.equals("m3")) setTheme(R.style.Theme_Sidebar_M3);
        else if (style.equals("old")) setTheme(R.style.Theme_Sidebar_Old);
        else setTheme(R.style.Theme_Sidebar_Auto);

        if (sp.getBoolean("is_first_launch", true)) {
            startActivity(new Intent(this, LanguageActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        findViewById(R.id.btnStart).setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, overlayRequestCode);
            } else {
                startSidebarService();
                Toast.makeText(this, getString(R.string.start_sidebar), Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnStop).setOnClickListener(v -> {
            stopService(new Intent(this, SidebarService.class));
            Toast.makeText(this, "侧边栏已关闭", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnSettings).setOnClickListener(v -> {
            isGoingToSettings = true;
            startActivity(new Intent(this, SettingsActivity.class));
        });

        if (!ShizukuShellHelper.isAvailable()) {
            new android.app.AlertDialog.Builder(this)
                .setTitle("Shizuku 未运行")
                .setMessage("小窗启动功能依赖 Shizuku，请确保 Shizuku 服务已启动！")
                .setPositiveButton("知道了", (dialog, which) -> dialog.dismiss())
                .show();
        } else if (!ShizukuShellHelper.hasPermission()) {
            new android.app.AlertDialog.Builder(this)
                .setTitle("需要授权")
                .setMessage("请点击确定前往授予 Shizuku 权限，否则无法小窗启动应用。")
                .setPositiveButton("去授权", (dialog, which) -> {
                    ShizukuShellHelper.requestPermission();
                })
                .setNegativeButton("取消", (dialog, which) -> dialog.dismiss())
                .show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isGoingToSettings = false;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == overlayRequestCode && Settings.canDrawOverlays(this)) {
            startSidebarService();
            Toast.makeText(this, getString(R.string.start_sidebar), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        SharedPreferences sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        if (sp.getBoolean("hide_recent_task", false) && !isGoingToSettings) {
            int taskId = getTaskId();
            ShizukuShellHelper.hideRecentTask(taskId);
            finishAndRemoveTask();
        }
    }

    private void startSidebarService() {
        Intent intent = new Intent(this, SidebarService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }
}