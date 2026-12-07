package com.joshepw.nexusfloatinghelper;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

/** 打开 Dock 中配置的应用 / 指定 Activity。 */
public final class AppLauncher {
    private static final String TAG = "AppLauncher";

    private AppLauncher() {
    }

    public static void openApp(Context context, String packageName, String activityName) {
        if (TextUtils.isEmpty(packageName)) {
            Log.w(TAG, "包名为空，忽略");
            return;
        }
        PackageManager pm = context.getPackageManager();
        try {
            Intent launchIntent = null;

            // 1. 优先打开用户指定的 Activity（必须属于该包，且能被解析）
            if (!TextUtils.isEmpty(activityName)) {
                Intent explicit = new Intent();
                explicit.setComponent(new ComponentName(packageName, activityName));
                if (explicit.resolveActivity(pm) != null) {
                    launchIntent = explicit;
                } else {
                    Log.w(TAG, "找不到指定的 Activity：" + activityName + "，改用默认入口");
                }
            }

            // 2. 应用的默认启动入口
            if (launchIntent == null) {
                launchIntent = pm.getLaunchIntentForPackage(packageName);
            }

            // 3. 兜底：在该包内查找 LAUNCHER Activity
            if (launchIntent == null) {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                intent.setPackage(packageName);
                if (intent.resolveActivity(pm) != null) {
                    launchIntent = intent;
                }
            }

            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launchIntent);
                Log.d(TAG, "已打开：" + packageName + (activityName != null ? " (" + activityName + ")" : ""));
            } else {
                // 实在打不开就跳到应用详情页，方便用户检查应用是否被卸载或禁用
                Intent settings = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                settings.setData(Uri.fromParts("package", packageName, null));
                settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(settings);
            }
        } catch (ActivityNotFoundException | SecurityException e) {
            // SecurityException：目标 Activity 未导出或需要权限
            Log.e(TAG, "打开应用失败：" + packageName, e);
        }
    }
}
