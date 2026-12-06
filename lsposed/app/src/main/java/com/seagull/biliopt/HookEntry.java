package com.seagull.biliopt;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookEntry implements IXposedHookLoadPackage {
    public static final String TAG = "[BiliOpt] ";
    private static final String TARGET_PKG = "tv.danmaku.bili";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PKG.equals(lpparam.packageName)) {
            return;
        }
        String processName = lpparam.processName != null ? lpparam.processName : "";
        log("Loaded in process: " + processName);

        PowerOptHooks.install(lpparam.classLoader, processName);

        // 主进程与 web/download 等进程均需屏蔽无用启动模块；UI/Story/广告主要在主进程
        StartupOptHooks.install(lpparam.classLoader, processName);

        if (TARGET_PKG.equals(processName) || processName.isEmpty()) {
            StoryRemovalHooks.install(lpparam.classLoader);
            AdBlockHooks.install(lpparam.classLoader);
        }
    }

    public static void log(String msg) {
        if (BuildConfig.ENABLE_DIAGNOSTICS) {
            XposedBridge.log(TAG + msg);
        }
    }

    public static void logError(String msg, Throwable t) {
        if (BuildConfig.ENABLE_DIAGNOSTICS) {
            XposedBridge.log(TAG + "[ERR] " + msg + ": " + t);
        }
    }
}
