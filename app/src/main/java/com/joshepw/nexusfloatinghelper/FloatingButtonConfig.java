package com.joshepw.nexusfloatinghelper;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 悬浮 Dock 的外观与行为配置。
 *
 * 兼容性：SharedPreferences 文件名 "FloatingButtonPrefs" 与所有旧键名保持不变，
 * 升级后用户原有配置可直接沿用。新增的键只有 drag_position_x / drag_position_y（拖动后的位置）。
 */
public final class FloatingButtonConfig {
    private static final String PREFS_NAME = "FloatingButtonPrefs";
    private static final String KEY_ICON_SIZE = "icon_size";
    private static final String KEY_POSITION = "position";
    private static final String KEY_BORDER_RADIUS = "border_radius";
    private static final String KEY_BACKGROUND_COLOR = "background_color";
    private static final String KEY_BACKGROUND_ALPHA = "background_alpha";
    private static final String KEY_ICON_COLOR = "icon_color";
    private static final String KEY_ICON_ALPHA = "icon_alpha";
    private static final String KEY_ICON_GAP = "icon_gap";
    private static final String KEY_ICON_PADDING = "icon_padding";
    private static final String KEY_POSITION_MARGIN_X = "position_margin_x";
    private static final String KEY_POSITION_MARGIN_Y = "position_margin_y";
    private static final String KEY_LEGACY_POSITION_MARGIN = "position_margin";
    private static final String KEY_AUTO_START_PACKAGE = "auto_start_package";
    private static final String KEY_AUTO_START_ACTIVITY = "auto_start_activity";
    /** 本次开机是否已经打开过“开机自动启动应用” */
    private static final String KEY_AUTO_START_LAUNCHED = "auto_start_launched";
    private static final String KEY_DOCK_DRAGGABLE = "dock_draggable";
    /** 取值："hide_on_action" 或 "hide_after_time"（旧值 "fixed" 自动迁移为 hide_on_action） */
    private static final String KEY_DOCK_BEHAVIOR = "dock_behavior";
    /** 自动隐藏超时，单位毫秒 */
    private static final String KEY_DOCK_HIDE_TIMEOUT = "dock_hide_timeout";
    /** 新增：可拖动模式下用户拖到的位置（像素，左上角为原点） */
    private static final String KEY_DRAG_X = "drag_position_x";
    private static final String KEY_DRAG_Y = "drag_position_y";

    public static final String BEHAVIOR_HIDE_ON_ACTION = "hide_on_action";
    public static final String BEHAVIOR_HIDE_AFTER_TIME = "hide_after_time";

    /** 与界面下拉框顺序一致的位置取值 */
    public static final String[] POSITIONS = {
        "top_left", "top_center", "top_right",
        "center_left", "center_right",
        "bottom_left", "bottom_center", "bottom_right"
    };

    private static final int DEFAULT_ICON_SIZE = 24;
    private static final String DEFAULT_POSITION = "bottom_right";
    private static final int DEFAULT_BORDER_RADIUS = 8;
    private static final int DEFAULT_BACKGROUND_COLOR = 0x000000;
    private static final int DEFAULT_BACKGROUND_ALPHA = 128;
    private static final int DEFAULT_ICON_COLOR = 0xFFFFFF;
    private static final int DEFAULT_ICON_ALPHA = 255;
    private static final int DEFAULT_ICON_GAP = 8;
    private static final int DEFAULT_ICON_PADDING = 0;
    private static final int DEFAULT_POSITION_MARGIN_X = 16;
    private static final int DEFAULT_POSITION_MARGIN_Y = 16;
    private static final int DEFAULT_HIDE_TIMEOUT_MS = 5000;

    private FloatingButtonConfig() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    // ---------- 图标 ----------

    public static void saveIconSize(Context context, int size) {
        prefs(context).edit().putInt(KEY_ICON_SIZE, size).apply();
    }

    public static int getIconSize(Context context) {
        return clamp(prefs(context).getInt(KEY_ICON_SIZE, DEFAULT_ICON_SIZE), 1, 200);
    }

    public static void saveIconColor(Context context, int color) {
        prefs(context).edit().putInt(KEY_ICON_COLOR, color).apply();
    }

    public static int getIconColor(Context context) {
        return prefs(context).getInt(KEY_ICON_COLOR, DEFAULT_ICON_COLOR);
    }

    public static void saveIconAlpha(Context context, int alpha) {
        prefs(context).edit().putInt(KEY_ICON_ALPHA, alpha).apply();
    }

    public static int getIconAlpha(Context context) {
        return clamp(prefs(context).getInt(KEY_ICON_ALPHA, DEFAULT_ICON_ALPHA), 0, 255);
    }

    public static void saveIconGap(Context context, int gapDp) {
        prefs(context).edit().putInt(KEY_ICON_GAP, gapDp).apply();
    }

    public static int getIconGap(Context context) {
        return clamp(prefs(context).getInt(KEY_ICON_GAP, DEFAULT_ICON_GAP), 0, 50);
    }

    public static void saveIconPadding(Context context, int paddingDp) {
        prefs(context).edit().putInt(KEY_ICON_PADDING, paddingDp).apply();
    }

    public static int getIconPadding(Context context) {
        return clamp(prefs(context).getInt(KEY_ICON_PADDING, DEFAULT_ICON_PADDING), 0, 50);
    }

    /** 图标颜色（含透明度）的 ARGB 值 */
    public static int getIconArgb(Context context) {
        return (getIconAlpha(context) << 24) | (getIconColor(context) & 0x00FFFFFF);
    }

    // ---------- 背景 ----------

    public static void saveBorderRadius(Context context, int radiusDp) {
        prefs(context).edit().putInt(KEY_BORDER_RADIUS, radiusDp).apply();
    }

    public static int getBorderRadius(Context context) {
        return clamp(prefs(context).getInt(KEY_BORDER_RADIUS, DEFAULT_BORDER_RADIUS), 0, 100);
    }

    public static void saveBackgroundColor(Context context, int color) {
        prefs(context).edit().putInt(KEY_BACKGROUND_COLOR, color).apply();
    }

    public static int getBackgroundColor(Context context) {
        return prefs(context).getInt(KEY_BACKGROUND_COLOR, DEFAULT_BACKGROUND_COLOR);
    }

    public static void saveBackgroundAlpha(Context context, int alpha) {
        prefs(context).edit().putInt(KEY_BACKGROUND_ALPHA, alpha).apply();
    }

    public static int getBackgroundAlpha(Context context) {
        return clamp(prefs(context).getInt(KEY_BACKGROUND_ALPHA, DEFAULT_BACKGROUND_ALPHA), 0, 255);
    }

    /** 背景颜色（含透明度）的 ARGB 值 */
    public static int getBackgroundArgb(Context context) {
        return (getBackgroundAlpha(context) << 24) | (getBackgroundColor(context) & 0x00FFFFFF);
    }

    // ---------- 位置 ----------

    public static void savePosition(Context context, String position) {
        if (!position.equals(getPosition(context))) {
            // 用户重新选了预设位置，之前拖动的位置作废
            clearDragPosition(context);
        }
        prefs(context).edit().putString(KEY_POSITION, position).apply();
    }

    public static String getPosition(Context context) {
        String position = prefs(context).getString(KEY_POSITION, DEFAULT_POSITION);
        if ("center_center".equals(position)) {
            // 旧版本曾有 center_center，现已不支持
            prefs(context).edit().putString(KEY_POSITION, "center_left").apply();
            return "center_left";
        }
        for (String p : POSITIONS) {
            if (p.equals(position)) {
                return position;
            }
        }
        return DEFAULT_POSITION;
    }

    public static void savePositionMarginX(Context context, int marginDp) {
        if (marginDp != getPositionMarginX(context)) {
            clearDragPosition(context);
        }
        prefs(context).edit().putInt(KEY_POSITION_MARGIN_X, marginDp).apply();
    }

    public static int getPositionMarginX(Context context) {
        return clamp(prefs(context).getInt(KEY_POSITION_MARGIN_X, DEFAULT_POSITION_MARGIN_X), -200, 200);
    }

    public static void savePositionMarginY(Context context, int marginDp) {
        if (marginDp != getPositionMarginY(context)) {
            clearDragPosition(context);
        }
        prefs(context).edit().putInt(KEY_POSITION_MARGIN_Y, marginDp).apply();
    }

    public static int getPositionMarginY(Context context) {
        return clamp(prefs(context).getInt(KEY_POSITION_MARGIN_Y, DEFAULT_POSITION_MARGIN_Y), -200, 200);
    }

    /** 把旧版单一的 position_margin 迁移成 X / Y 两个边距 */
    public static void migrateOldPositionMargin(Context context) {
        SharedPreferences p = prefs(context);
        if (p.contains(KEY_LEGACY_POSITION_MARGIN) && !p.contains(KEY_POSITION_MARGIN_X)) {
            int oldMargin = p.getInt(KEY_LEGACY_POSITION_MARGIN, DEFAULT_POSITION_MARGIN_X);
            p.edit()
                .putInt(KEY_POSITION_MARGIN_X, oldMargin)
                .putInt(KEY_POSITION_MARGIN_Y, oldMargin)
                .remove(KEY_LEGACY_POSITION_MARGIN)
                .apply();
        }
    }

    // ---------- 拖动位置（新增） ----------

    public static void saveDragPosition(Context context, int x, int y) {
        prefs(context).edit().putInt(KEY_DRAG_X, x).putInt(KEY_DRAG_Y, y).apply();
    }

    public static boolean hasDragPosition(Context context) {
        SharedPreferences p = prefs(context);
        return p.contains(KEY_DRAG_X) && p.contains(KEY_DRAG_Y);
    }

    public static int getDragX(Context context) {
        return prefs(context).getInt(KEY_DRAG_X, 0);
    }

    public static int getDragY(Context context) {
        return prefs(context).getInt(KEY_DRAG_Y, 0);
    }

    public static void clearDragPosition(Context context) {
        prefs(context).edit().remove(KEY_DRAG_X).remove(KEY_DRAG_Y).apply();
    }

    // ---------- 开机自动启动应用 ----------

    public static void saveAutoStartApp(Context context, String packageName, String activityName) {
        prefs(context).edit()
            .putString(KEY_AUTO_START_PACKAGE, packageName)
            .putString(KEY_AUTO_START_ACTIVITY, activityName)
            .apply();
    }

    public static void clearAutoStartApp(Context context) {
        prefs(context).edit()
            .remove(KEY_AUTO_START_PACKAGE)
            .remove(KEY_AUTO_START_ACTIVITY)
            .apply();
    }

    public static String getAutoStartPackage(Context context) {
        return prefs(context).getString(KEY_AUTO_START_PACKAGE, null);
    }

    public static String getAutoStartActivity(Context context) {
        return prefs(context).getString(KEY_AUTO_START_ACTIVITY, null);
    }

    public static boolean isAutoStartApp(Context context, String packageName, String activityName) {
        String savedPackage = getAutoStartPackage(context);
        String savedActivity = getAutoStartActivity(context);
        if (savedPackage == null || packageName == null || !savedPackage.equals(packageName)) {
            return false;
        }
        if (savedActivity == null || activityName == null) {
            return savedActivity == null && activityName == null;
        }
        return savedActivity.equals(activityName);
    }

    public static void setAutoStartLaunched(Context context, boolean launched) {
        prefs(context).edit().putBoolean(KEY_AUTO_START_LAUNCHED, launched).apply();
    }

    public static boolean isAutoStartLaunched(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_START_LAUNCHED, false);
    }

    // ---------- 行为 ----------

    public static void saveDockDraggable(Context context, boolean draggable) {
        if (!draggable) {
            clearDragPosition(context);
        }
        prefs(context).edit().putBoolean(KEY_DOCK_DRAGGABLE, draggable).apply();
    }

    public static boolean isDockDraggable(Context context) {
        return prefs(context).getBoolean(KEY_DOCK_DRAGGABLE, false);
    }

    public static void saveDockBehavior(Context context, String behavior) {
        prefs(context).edit().putString(KEY_DOCK_BEHAVIOR, behavior).apply();
    }

    public static String getDockBehavior(Context context) {
        String behavior = prefs(context).getString(KEY_DOCK_BEHAVIOR, BEHAVIOR_HIDE_ON_ACTION);
        if (BEHAVIOR_HIDE_AFTER_TIME.equals(behavior)) {
            return behavior;
        }
        if (!BEHAVIOR_HIDE_ON_ACTION.equals(behavior)) {
            // 旧值 "fixed" 或未知值统一迁移为 hide_on_action
            saveDockBehavior(context, BEHAVIOR_HIDE_ON_ACTION);
        }
        return BEHAVIOR_HIDE_ON_ACTION;
    }

    public static void saveDockHideTimeout(Context context, int timeoutMs) {
        prefs(context).edit().putInt(KEY_DOCK_HIDE_TIMEOUT, timeoutMs).apply();
    }

    public static int getDockHideTimeout(Context context) {
        return clamp(prefs(context).getInt(KEY_DOCK_HIDE_TIMEOUT, DEFAULT_HIDE_TIMEOUT_MS), 1000, 60000);
    }
}
