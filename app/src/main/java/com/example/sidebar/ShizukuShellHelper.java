package com.example.sidebar;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.util.DisplayMetrics;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

public class ShizukuShellHelper {
    public static final int REQUEST_CODE = 1001;

    public static boolean isAvailable() {
        try { return Shizuku.pingBinder(); } catch (Exception e) { return false; }
    }

    public static boolean hasPermission() {
        try { return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; } catch (Exception e) { return false; }
    }

    public static void requestPermission() {
        if (isAvailable() && !hasPermission()) {
            try { Shizuku.requestPermission(REQUEST_CODE); } catch (Exception e) { e.printStackTrace(); }
        }
    }

    public static String exec(String command) {
        if (!isAvailable() || !hasPermission()) return "Shizuku 未连接或未授权";
        try {
            Method method = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            method.setAccessible(true);
            Object obj = method.invoke(null, new String[]{"sh", "-c", command}, null, null);
            if (obj == null) return "反射启动进程失败";
            Process process = (Process) obj;
            process.getOutputStream().close();
            
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            BufferedReader errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()));
            StringBuilder output = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) output.append(line).append("\n");
            while ((line = errorReader.readLine()) != null) output.append(line).append("\n");
            
            process.waitFor();
            return output.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "异常: " + e.getMessage();
        }
    }

    // 精准移除指定的 TaskId
    public static void hideRecentTask(int taskId) {
        // 多管齐下，确保在各种安卓版本和 ROM 上生效
        exec("am task remove " + taskId);
        exec("cmd activity remove-task " + taskId);
        exec("am stack remove " + taskId);
    }

    public static String getComponent(Context context, String packageName) {
        try {
            Intent intent = context.getPackageManager().getLaunchIntentForPackage(packageName);
            if (intent != null && intent.getComponent() != null) {
                return intent.getComponent().flattenToShortString();
            }
        } catch (Exception ignored) {}
        return packageName;
    }

    public static String launchCustomFreeform(Context context, String packageName) {
        exec("settings put global enable_freeform_support 1");
        exec("settings put secure force_resizable_activities 1");
        String component = getComponent(context, packageName);

        int windowWidthDp = 300;
        int windowHeightDp = 450;
        try {
            SharedPreferences sp = context.getSharedPreferences("sidebar_settings", Context.MODE_PRIVATE);
            windowWidthDp = sp.getInt("window_width", 300);
            windowHeightDp = sp.getInt("window_height", 450);
        } catch (Exception ignored) {}

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int screenWidth = dm.widthPixels;
        int screenHeight = dm.heightPixels;
        float density = dm.density;

        int widthPx = Math.min((int) (windowWidthDp * density), screenWidth);
        int heightPx = Math.min((int) (windowHeightDp * density), screenHeight);

        int left = (screenWidth - widthPx) / 2;
        int top = (screenHeight - heightPx) / 2;
        String bounds = left + "," + top + "," + (left + widthPx) + "," + (top + heightPx);

        String result = exec("am start -n " + component + " --windowingMode 5 --bounds " + bounds);
        if (result == null || result.contains("Error") || result.contains("Exception") || result.contains("unable")) {
            result = exec("am start -n " + component + " --windowingMode 5 --activity-bounds " + bounds);
        }
        
        if (result == null || result.contains("Error") || result.contains("Exception") || result.contains("unable")) {
            return result != null ? result.trim() : "Unknown Error";
        }
        return null;
    }

    public static String launchDefaultFreeform(Context context, String packageName) {
        String component = getComponent(context, packageName);
        String result = exec("am start -n " + component + " --windowingMode 5");
        if (result == null || result.contains("Error") || result.contains("Exception")) {
            return result != null ? result.trim() : "Unknown Error";
        }
        return null;
    }

    public static String launchFullscreen(Context context, String packageName) {
        String component = getComponent(context, packageName);
        String result = exec("am start -n " + component);
        if (result == null || result.contains("Error") || result.contains("Exception")) {
            return result != null ? result.trim() : "Unknown Error";
        }
        return null;
    }
}