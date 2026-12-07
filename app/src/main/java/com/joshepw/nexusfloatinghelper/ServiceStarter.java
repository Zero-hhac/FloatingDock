package com.joshepw.nexusfloatinghelper;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.ContextCompat;

/** 统一的服务启动入口，避免各处重复 startForegroundService 的版本判断。 */
public final class ServiceStarter {
    private static final String TAG = "ServiceStarter";

    private ServiceStarter() {
    }

    /**
     * 启动悬浮 Dock 前台服务。没有悬浮窗权限时不启动（启动了也显示不出来）。
     *
     * @return 是否成功发出启动请求
     */
    public static boolean start(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            Log.w(TAG, "没有悬浮窗权限，不启动服务");
            return false;
        }
        try {
            ContextCompat.startForegroundService(context, new Intent(context, BackgroundService.class));
            return true;
        } catch (Exception e) {
            // Android 12+ 后台启动前台服务受限时会抛 ForegroundServiceStartNotAllowedException
            Log.e(TAG, "启动服务失败", e);
            return false;
        }
    }
}
