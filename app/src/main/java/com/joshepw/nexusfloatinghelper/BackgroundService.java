package com.joshepw.nexusfloatinghelper;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/**
 * 前台服务：维持悬浮 Dock 常驻。
 *
 * 重构后只负责：前台通知、监听应用内部配置广播、屏幕变化、开机自动打开应用。
 * 窗口相关逻辑全部在 {@link DockWindowController}。
 */
public class BackgroundService extends Service {
    private static final String TAG = "BackgroundService";
    private static final int NOTIFICATION_ID = 1;
    private static final String CHANNEL_ID = "BackgroundServiceChannel";
    private static final long AUTO_START_DELAY_MS = 2000;

    private DockWindowController dock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered;
    private int lastOrientation = Configuration.ORIENTATION_UNDEFINED;
    private int lastScreenWidthDp;
    private int lastScreenHeightDp;

    private final BroadcastReceiver configUpdateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null || dock == null) return;

            switch (action) {
                case DockIntents.ACTION_UPDATE_DOCK_CONFIG:
                    dock.onFullConfigChanged();
                    break;
                case DockIntents.ACTION_UPDATE_ICON_SIZE:
                    dock.onIconStyleChanged();
                    break;
                case DockIntents.ACTION_UPDATE_POSITION:
                    dock.onPositionChanged();
                    break;
                case DockIntents.ACTION_UPDATE_BACKGROUND:
                    dock.onBackgroundChanged();
                    break;
                case DockIntents.ACTION_UPDATE_ICONS:
                    dock.onIconsChanged();
                    break;
                case DockIntents.ACTION_HIDE_DOCK:
                    dock.hide();
                    break;
                default:
                    break;
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "服务已创建");
        MaterialSymbolsMapper.initialize(this);
        createNotificationChannel();
        dock = new DockWindowController(this);
        rememberScreen(getResources().getConfiguration());

        IntentFilter filter = new IntentFilter();
        filter.addAction(DockIntents.ACTION_UPDATE_DOCK_CONFIG);
        filter.addAction(DockIntents.ACTION_UPDATE_ICON_SIZE);
        filter.addAction(DockIntents.ACTION_UPDATE_POSITION);
        filter.addAction(DockIntents.ACTION_UPDATE_BACKGROUND);
        filter.addAction(DockIntents.ACTION_UPDATE_ICONS);
        filter.addAction(DockIntents.ACTION_HIDE_DOCK);
        // 所有 Android 版本都以“不导出”注册，外部应用无法向它发送广播
        ContextCompat.registerReceiver(this, configUpdateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        receiverRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "服务已启动");
        try {
            int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
            ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), type);
        } catch (Exception e) {
            // 例如 Android 12+ 在不允许的时机从后台启动
            Log.e(TAG, "无法进入前台，停止服务", e);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) {
            if (!dock.isAttached()) {
                dock.show();
            }
        } else {
            Log.w(TAG, "没有悬浮窗权限，无法显示 Dock");
        }

        launchAutoStartApp();
        return START_STICKY;
    }

    private Notification buildNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.notification_channel_desc));
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    /** 每次开机只自动打开一次用户设置的“开机启动应用”。 */
    private void launchAutoStartApp() {
        if (FloatingButtonConfig.isAutoStartLaunched(this)) {
            return;
        }
        final String packageName = FloatingButtonConfig.getAutoStartPackage(this);
        final String activityName = FloatingButtonConfig.getAutoStartActivity(this);
        if (TextUtils.isEmpty(packageName)) {
            return;
        }
        // 先标记，防止服务被多次 onStartCommand 时重复打开
        FloatingButtonConfig.setAutoStartLaunched(this, true);
        Log.d(TAG, "准备打开开机启动应用：" + packageName);
        handler.postDelayed(() -> AppLauncher.openApp(this, packageName, activityName), AUTO_START_DELAY_MS);
    }

    private void rememberScreen(Configuration c) {
        lastOrientation = c.orientation;
        lastScreenWidthDp = c.screenWidthDp;
        lastScreenHeightDp = c.screenHeightDp;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean screenChanged = newConfig.orientation != lastOrientation
            || newConfig.screenWidthDp != lastScreenWidthDp
            || newConfig.screenHeightDp != lastScreenHeightDp;
        rememberScreen(newConfig);
        if (screenChanged && dock != null) {
            Log.d(TAG, "屏幕尺寸 / 方向变化，重新定位 Dock");
            dock.onScreenChanged();
        }
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "服务已销毁");
        handler.removeCallbacksAndMessages(null);
        if (receiverRegistered) {
            try {
                unregisterReceiver(configUpdateReceiver);
            } catch (IllegalArgumentException e) {
                Log.w(TAG, "广播接收器未注册", e);
            }
            receiverRegistered = false;
        }
        if (dock != null) {
            dock.remove();
            dock = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
