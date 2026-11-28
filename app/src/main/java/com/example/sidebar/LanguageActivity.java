package com.example.sidebar;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;

import java.util.Locale;

public class LanguageActivity extends Activity {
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
        
        // 首次启动语言页也使用同步系统主题
        SharedPreferences sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        String style = sp.getString("ui_style", "auto");
        if (style.equals("m3")) setTheme(R.style.Theme_Sidebar_M3);
        else if (style.equals("old")) setTheme(R.style.Theme_Sidebar_Old);
        else setTheme(R.style.Theme_Sidebar_Auto);

        setContentView(R.layout.activity_language);

        findViewById(R.id.btnChinese).setOnClickListener(v -> setLanguage("zh"));
        findViewById(R.id.btnEnglish).setOnClickListener(v -> setLanguage("en"));
    }

    private void setLanguage(String lang) {
        SharedPreferences sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        sp.edit()
          .putString("app_language", lang)
          .putBoolean("is_first_launch", false)
          .apply();
        
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}