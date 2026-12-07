package com.joshepw.nexusfloatinghelper;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Dock 中应用 / 动作列表的存取。
 * 存储格式保持不变：SharedPreferences "DockAppPrefs" 中键 "dock_apps" 的 Gson JSON 数组。
 */
public final class DockAppManager {
    private static final String TAG = "DockAppManager";
    private static final String PREFS_NAME = "DockAppPrefs";
    private static final String KEY_DOCK_APPS = "dock_apps";
    private static final Gson GSON = new Gson();

    private DockAppManager() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void saveDockApps(Context context, List<DockApp> dockApps) {
        prefs(context).edit().putString(KEY_DOCK_APPS, GSON.toJson(dockApps)).apply();
    }

    public static List<DockApp> getDockApps(Context context) {
        String json = prefs(context).getString(KEY_DOCK_APPS, null);
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            Type type = new TypeToken<List<DockApp>>() { }.getType();
            List<DockApp> apps = GSON.fromJson(json, type);
            if (apps == null) {
                return new ArrayList<>();
            }
            // 过滤掉损坏的条目，防止后续空指针
            List<DockApp> result = new ArrayList<>(apps.size());
            for (DockApp app : apps) {
                if (app != null) {
                    result.add(app);
                }
            }
            return result;
        } catch (JsonParseException | IllegalStateException e) {
            // 数据损坏时不要让整个应用崩溃
            Log.e(TAG, "Dock 配置解析失败，返回空列表", e);
            return new ArrayList<>();
        }
    }

    public static void addDockApp(Context context, DockApp dockApp) {
        List<DockApp> apps = getDockApps(context);
        apps.add(dockApp);
        saveDockApps(context, apps);
    }

    public static void removeDockApp(Context context, int index) {
        List<DockApp> apps = getDockApps(context);
        if (index >= 0 && index < apps.size()) {
            apps.remove(index);
            saveDockApps(context, apps);
        }
    }

    public static void updateDockApp(Context context, int index, DockApp dockApp) {
        List<DockApp> apps = getDockApps(context);
        if (index >= 0 && index < apps.size()) {
            apps.set(index, dockApp);
            saveDockApps(context, apps);
        }
    }

    public static void reorderDockApps(Context context, int fromPosition, int toPosition) {
        List<DockApp> apps = getDockApps(context);
        if (fromPosition >= 0 && fromPosition < apps.size()
            && toPosition >= 0 && toPosition < apps.size()
            && fromPosition != toPosition) {
            DockApp movedApp = apps.remove(fromPosition);
            apps.add(toPosition, movedApp);
            for (int i = 0; i < apps.size(); i++) {
                apps.get(i).setIndex(i);
            }
            saveDockApps(context, apps);
        }
    }
}
