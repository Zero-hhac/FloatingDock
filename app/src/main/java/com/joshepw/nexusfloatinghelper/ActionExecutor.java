package com.joshepw.nexusfloatinghelper;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.SystemClock;
import android.telecom.TelecomManager;
import android.util.Log;
import android.view.KeyEvent;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

/**
 * 系统动作执行器。
 *
 * 旧版本用 Instrumentation.sendKeyDownUpSync 模拟按键，这需要 INJECT_EVENTS 签名级权限，
 * 普通应用在真机上调用会直接抛 SecurityException（而且不能在主线程调用），
 * 所以“返回 / 最近任务”等动作在大多数手机上完全无效。
 *
 * 现在的实现全部走公开 API：
 * - 返回 / 主页 / 最近任务：无障碍服务 performGlobalAction（主页额外有 Launcher Intent 兜底）
 * - 音量：AudioManager.adjustStreamVolume
 * - 媒体控制：AudioManager.dispatchMediaKeyEvent（交给当前活跃的媒体会话）
 * - 接听 / 挂断：TelecomManager（需要运行时授予 ANSWER_PHONE_CALLS）
 * - 语音助手：ACTION_VOICE_COMMAND，失败时退回 ACTION_ASSIST
 */
public final class ActionExecutor {
    private static final String TAG = "ActionExecutor";

    private ActionExecutor() {
    }

    public static boolean executeAction(Context context, String actionId) {
        if (actionId == null || actionId.isEmpty()) {
            Log.e(TAG, "actionId 为空");
            return false;
        }

        try {
            switch (actionId) {
                case "home":
                    return executeHome(context);
                case "back":
                    return executeGlobal(context, AccessibilityService.GLOBAL_ACTION_BACK);
                case "recent":
                    return executeGlobal(context, AccessibilityService.GLOBAL_ACTION_RECENTS);

                case "volume_up":
                    return adjustVolume(context, AudioManager.ADJUST_RAISE);
                case "volume_down":
                    return adjustVolume(context, AudioManager.ADJUST_LOWER);
                case "volume_mute":
                    return adjustVolume(context, AudioManager.ADJUST_TOGGLE_MUTE);

                case "media_play":
                    return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY);
                case "media_pause":
                    return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE);
                case "media_next":
                    return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT);
                case "media_previous":
                    return dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS);

                case "answer_call":
                    return answerCall(context);
                case "end_call":
                    return endCall(context);

                case "voice_assistant":
                    return startVoiceAssistant(context);

                case "hide_dock":
                    return hideDock(context);

                default:
                    Log.w(TAG, "未知的动作：" + actionId);
                    return false;
            }
        } catch (Exception e) {
            Log.e(TAG, "执行动作出错：" + actionId, e);
            return false;
        }
    }

    // ---------------- 导航类（无障碍） ----------------

    private static boolean executeGlobal(Context context, int globalAction) {
        if (DockAccessibilityService.performGlobal(globalAction)) {
            return true;
        }
        Log.w(TAG, "无障碍服务未开启，无法执行全局动作：" + globalAction);
        Toast.makeText(context, R.string.accessibility_required_toast, Toast.LENGTH_LONG).show();
        return false;
    }

    private static boolean executeHome(Context context) {
        if (DockAccessibilityService.performGlobal(AccessibilityService.GLOBAL_ACTION_HOME)) {
            return true;
        }
        // 兜底：未开启无障碍时用 Launcher Intent 回到桌面
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "通过 Intent 返回桌面失败", e);
            return false;
        }
    }

    // ---------------- 音量 / 媒体 ----------------

    private static boolean adjustVolume(Context context, int direction) {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) {
            return false;
        }
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        return true;
    }

    private static boolean dispatchMediaKey(Context context, int keyCode) {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) {
            return false;
        }
        long now = SystemClock.uptimeMillis();
        audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0));
        audioManager.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0));
        return true;
    }

    // ---------------- 通话 ----------------

    private static boolean hasCallPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return false;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS)
            == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings({"MissingPermission", "deprecation"})
    private static boolean answerCall(Context context) {
        if (!hasCallPermission(context)) {
            Toast.makeText(context, R.string.call_permission_required_toast, Toast.LENGTH_LONG).show();
            return false;
        }
        TelecomManager telecomManager = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
        if (telecomManager == null) {
            return false;
        }
        telecomManager.acceptRingingCall();
        return true;
    }

    @SuppressWarnings({"MissingPermission", "deprecation"})
    private static boolean endCall(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !hasCallPermission(context)) {
            Toast.makeText(context, R.string.call_permission_required_toast, Toast.LENGTH_LONG).show();
            return false;
        }
        TelecomManager telecomManager = (TelecomManager) context.getSystemService(Context.TELECOM_SERVICE);
        return telecomManager != null && telecomManager.endCall();
    }

    // ---------------- 其他 ----------------

    private static boolean startVoiceAssistant(Context context) {
        String[] actions = {Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST};
        for (String action : actions) {
            try {
                Intent intent = new Intent(action);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return true;
            } catch (ActivityNotFoundException e) {
                Log.w(TAG, "没有应用处理 " + action);
            }
        }
        return false;
    }

    private static boolean hideDock(Context context) {
        Intent intent = new Intent(DockIntents.ACTION_HIDE_DOCK);
        intent.setPackage(context.getPackageName());
        context.sendBroadcast(intent);
        return true;
    }
}
