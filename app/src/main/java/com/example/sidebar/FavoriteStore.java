package com.example.sidebar;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

public class FavoriteStore {
    private static final String PREF = "favorites_v2"; // 改了名字，绕过旧数据
    private static final String KEY = "packages";

    public static List<String> load(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<String> list = new ArrayList<>();
        try {
            String str = sp.getString(KEY, "");
            if (!str.isEmpty()) {
                for (String s : str.split(",")) {
                    list.add(s);
                }
            }
        } catch (Exception e) {
            sp.edit().remove(KEY).apply();
        }
        return list;
    }

    public static void save(Context context, List<String> packages) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < packages.size(); i++) {
            sb.append(packages.get(i));
            if (i < packages.size() - 1) sb.append(",");
        }
        SharedPreferences sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        sp.edit().putString(KEY, sb.toString()).apply();
    }

    public static void toggle(Context context, String pkg) {
        List<String> current = load(context);
        if (current.contains(pkg)) {
            current.remove(pkg);
        } else {
            current.add(pkg);
        }
        save(context, current);
    }
}