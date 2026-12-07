package com.joshepw.nexusfloatinghelper;

/**
 * 应用内部广播的 Action 常量。
 * 字符串值与旧版本保持一致；所有广播都通过 setPackage 只发给本应用，
 * 接收方以 RECEIVER_NOT_EXPORTED 注册，外部应用无法伪造。
 */
public final class DockIntents {
    public static final String ACTION_UPDATE_DOCK_CONFIG = "UPDATE_DOCK_CONFIG";
    public static final String ACTION_UPDATE_ICON_SIZE = "UPDATE_ICON_SIZE";
    public static final String ACTION_UPDATE_POSITION = "UPDATE_POSITION";
    public static final String ACTION_UPDATE_BACKGROUND = "UPDATE_BACKGROUND";
    public static final String ACTION_UPDATE_ICONS = "UPDATE_ICONS";
    public static final String ACTION_HIDE_DOCK = "HIDE_DOCK_ACTION";

    private DockIntents() {
    }
}
