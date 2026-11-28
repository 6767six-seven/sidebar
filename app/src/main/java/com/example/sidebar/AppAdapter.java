package com.example.sidebar;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class AppAdapter extends RecyclerView.Adapter<AppAdapter.VH> {
    private List<AppInfo> items = new ArrayList<>();
    private final OnAppClickListener onLaunch;
    private final OnAppClickListener onToggleFavorite;

    public interface OnAppClickListener {
        void onClick(AppInfo app);
    }

    public AppAdapter(List<AppInfo> initial, OnAppClickListener onLaunch, OnAppClickListener onToggleFavorite) {
        this.items = new ArrayList<>(initial);
        this.onLaunch = onLaunch;
        this.onToggleFavorite = onToggleFavorite;
    }

    public List<AppInfo> getItems() {
        return items;
    }

    public void submit(List<AppInfo> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    public void moveItem(int from, int to) {
        AppInfo item = items.remove(from);
        items.add(to, item);
        notifyItemMoved(from, to);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        AppInfo app = items.get(position);
        holder.icon.setImageDrawable(app.icon);
        holder.label.setText(app.label);
        
        SharedPreferences sp = holder.itemView.getContext().getSharedPreferences("sidebar_settings", Context.MODE_PRIVATE);
        String style = sp.getString("sidebar_ui_style", "auto");
        
        // 核心修复：判断当前是否处于深色模式
        boolean isDarkMode;
        if (style.equals("m3")) {
            isDarkMode = false; // M3 强制浅色
        } else if (style.equals("old")) {
            isDarkMode = true;  // 极客风强制深色
        } else {
            // 同步系统：读取系统的深色模式状态
            int nightModeFlags = holder.itemView.getContext().getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            isDarkMode = nightModeFlags == Configuration.UI_MODE_NIGHT_YES;
        }
        
        // 根据深浅模式赋予文字颜色
        if (isDarkMode) {
            holder.label.setTextColor(Color.parseColor("#EEEEEE")); // 深色背景用浅色字
        } else {
            holder.label.setTextColor(Color.parseColor("#1D1B20")); // 浅色背景用深色字
        }
        
        // 点击启动
        holder.itemView.setOnClickListener(v -> {
            if (onLaunch != null) onLaunch.onClick(app);
        });
        
        // 长按添加/移除
        holder.itemView.setOnLongClickListener(v -> {
            if (onToggleFavorite != null) {
                onToggleFavorite.onClick(app);
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView label;

        public VH(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.ivIcon);
            label = itemView.findViewById(R.id.tvLabel);
        }
    }
}