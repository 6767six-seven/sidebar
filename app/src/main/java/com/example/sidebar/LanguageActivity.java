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
        // 首次启动默认中文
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
        setContentView(R.layout.activity_language);

        findViewById(R.id.btnChinese).setOnClickListener(v -> setLanguage("zh"));
        findViewById(R.id.btnEnglish).setOnClickListener(v -> setLanguage("en"));
    }

    private void setLanguage(String lang) {
        SharedPreferences sp = getSharedPreferences("sidebar_settings", MODE_PRIVATE);
        sp.edit()
          .putString("app_language", lang)
          .putBoolean("is_first_launch", false) // 标记不再首次启动
          .apply();
        
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}