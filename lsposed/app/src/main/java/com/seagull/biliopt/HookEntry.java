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

        OptConfig cfg = OptConfig.loadForXposed();

        PowerOptHooks.install(lpparam.classLoader, processName, cfg);
        StartupOptHooks.install(lpparam.classLoader, processName, cfg);

        if (TARGET_PKG.equals(processName) || processName.isEmpty()) {
            StoryRemovalHooks.install(lpparam.classLoader, cfg);
            AdBlockHooks.install(lpparam.classLoader, cfg);
            ContentCleanupHooks.install(lpparam.classLoader, cfg.cleanupRules);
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
