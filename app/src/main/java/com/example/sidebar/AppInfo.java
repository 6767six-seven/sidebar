package com.example.sidebar;

import android.graphics.drawable.Drawable;

public class AppInfo {
    public String packageName;
    public String label;
    public Drawable icon;

    public AppInfo(String packageName, String label, Drawable icon) {
        this.packageName = packageName;
        this.label = label;
        this.icon = icon;
    }
}