package com.joshepw.nexusfloatinghelper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * 开机 / 应用自身更新后自动启动悬浮 Dock 服务。
 *
 * 与旧版本的区别：
 * - 只处理 BOOT_COMPLETED 和 MY_PACKAGE_REPLACED（只在本应用被更新时触发）。
 *   旧版本还监听 PACKAGE_REPLACED，任何应用更新都会重启服务并重置“自动启动应用”标记。
 * - 去掉 LOCKED_BOOT_COMPLETED / directBootAware：解锁前读取 SharedPreferences 会抛异常。
 * - 去掉 QUICKBOOT_POWERON 这类非系统保护的广播，避免被其他应用伪造。
 * - 不再在广播接收器里 postDelayed（进程可能在回调前被回收）。
 */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        Log.d(TAG, "收到广播：" + action);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            // 新的一次开机，允许再次自动打开“开机启动应用”
            FloatingButtonConfig.setAutoStartLaunched(context, false);
            ServiceStarter.start(context);
        } else if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            ServiceStarter.start(context);
        }
    }
}
