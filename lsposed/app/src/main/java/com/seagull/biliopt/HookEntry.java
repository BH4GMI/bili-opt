package com.seagull.biliopt;

import android.util.Log;

import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;

public class HookEntry extends XposedModule {
    public static final String TAG = "BiliOpt";
    private static final String TARGET_PKG = "tv.danmaku.bili";

    private static volatile HookEntry instance;
    private static volatile String processName = "";

    public static HookEntry getModule() {
        return instance;
    }

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        instance = this;
        processName = param.getProcessName() != null ? param.getProcessName() : "";
    }

    @Override
    public void onPackageLoaded(PackageLoadedParam param) {
        if (!TARGET_PKG.equals(param.getPackageName())) {
            return;
        }
        String proc = processName != null ? processName : "";
        log("Loaded in process: " + proc);

        OptConfig cfg = OptConfig.loadForXposed(this);
        ClassLoader cl = param.getDefaultClassLoader();

        PowerOptHooks.install(cl, proc, cfg);
        StartupOptHooks.install(cl, proc, cfg);

        if (TARGET_PKG.equals(proc) || proc.isEmpty()) {
            StoryRemovalHooks.install(cl, cfg);
            AdBlockHooks.install(cl, cfg);
            ContentCleanupHooks.install(cl, cfg.cleanupRules);
        }
    }

    public static void log(String msg) {
        if (BuildConfig.ENABLE_DIAGNOSTICS && instance != null) {
            instance.log(Log.INFO, TAG, msg);
        }
    }

    public static void logError(String msg, Throwable t) {
        if (BuildConfig.ENABLE_DIAGNOSTICS && instance != null) {
            instance.log(Log.ERROR, TAG, "[ERR] " + msg, t);
        }
    }
}
