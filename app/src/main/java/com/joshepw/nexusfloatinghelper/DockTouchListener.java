package com.joshepw.nexusfloatinghelper;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Dock 及其图标的统一触摸处理：点击、长按后拖动。
 *
 * - 图标：长按 1 秒进入拖动；未拖动时抬起视为点击。
 * - Dock 空白处：长按 0.5 秒或直接滑动超过阈值进入拖动。
 * - Dock 处于隐藏状态时，任何点击都只负责把 Dock 拉出来。
 *
 * 旧版本给图标和容器各写了一套几乎相同的触摸逻辑，并在抬起后再 postDelayed 50ms 才执行点击。
 */
final class DockTouchListener implements View.OnTouchListener {

    interface Callback {
        boolean isDraggable();

        boolean isHidden();

        /** 拖动开始，返回当前窗口坐标 [x, y] */
        int[] onDragStart();

        void onDragMove(int x, int y);

        void onDragEnd();

        /** 点击；item 为 null 表示点在 Dock 空白处 */
        void onTap(DockApp item);
    }

    static final long ICON_LONG_PRESS_MS = 1000;
    static final long CONTAINER_LONG_PRESS_MS = 500;

    private final Callback callback;
    private final DockApp item;
    private final long longPressMs;
    private final boolean moveStartsDrag;
    private final int touchSlop;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private float downRawX;
    private float downRawY;
    private int startX;
    private int startY;
    private boolean dragging;
    private boolean movedBeyondSlop;
    private final Runnable longPress = this::startDrag;

    DockTouchListener(View view, Callback callback, DockApp item, long longPressMs, boolean moveStartsDrag) {
        this.callback = callback;
        this.item = item;
        this.longPressMs = longPressMs;
        this.moveStartsDrag = moveStartsDrag;
        this.touchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
    }

    private void startDrag() {
        if (dragging || !callback.isDraggable() || callback.isHidden()) {
            return;
        }
        dragging = true;
        int[] pos = callback.onDragStart();
        startX = pos[0];
        startY = pos[1];
    }

    @Override
    public boolean onTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                dragging = false;
                movedBeyondSlop = false;
                if (callback.isDraggable() && !callback.isHidden()) {
                    handler.postDelayed(longPress, longPressMs);
                }
                return true;

            case MotionEvent.ACTION_MOVE: {
                float dx = event.getRawX() - downRawX;
                float dy = event.getRawY() - downRawY;
                if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                    movedBeyondSlop = true;
                    if (!dragging && moveStartsDrag) {
                        handler.removeCallbacks(longPress);
                        startDrag();
                        // 从这里开始计算位移，避免窗口跳动
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        dx = 0;
                        dy = 0;
                    }
                }
                if (dragging) {
                    callback.onDragMove(startX + Math.round(dx), startY + Math.round(dy));
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
                handler.removeCallbacks(longPress);
                if (dragging) {
                    dragging = false;
                    callback.onDragEnd();
                } else if (!movedBeyondSlop) {
                    v.performClick();
                    callback.onTap(item);
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(longPress);
                if (dragging) {
                    dragging = false;
                    callback.onDragEnd();
                }
                return true;

            default:
                return false;
        }
    }
}
