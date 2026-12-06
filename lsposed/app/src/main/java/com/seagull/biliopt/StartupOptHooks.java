package com.seagull.biliopt;

import android.app.Application;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class StartupOptHooks {
    private static volatile Object savedMallContext = null;
    private static final AtomicBoolean mallBooted = new AtomicBoolean(false);
    private static volatile ClassLoader hostClassLoader = null;

    private StartupOptHooks() {}

    public static Object getUnitInstance(ClassLoader cl) {
        try {
            Class<?> unitCls = XposedHelpers.findClass("kotlin.Unit", cl);
            return XposedHelpers.getStaticObjectField(unitCls, "INSTANCE");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void install(ClassLoader cl, String processName) {
        hostClassLoader = cl;
        Object unit = getUnitInstance(cl);

        // 1. 跳过不需要的 Gripper 业务模块 (保留 music_module, bili_miui_relay_module, bangumi, column, dynamic, following)
        String[] skipBootMethods = {
                "bootAd",
                "bootGameCenter",
                "bootLive",
                "bootLiveHome",
                "bootLiveStreaming",
                "bootPUGV",
                "bootSmallApp"
        };
        try {
            Class<?> bootCls = XposedHelpers.findClass("com.bilibili.gripper.bootstrap.BootsStrapKt", cl);
            for (String m : skipBootMethods) {
                hookReturnUnit(bootCls, m, unit);
            }
            // 会员购 (bootMall): 启动时跳过，保存 GBiliContext 等点开再懒加载
            XposedBridge.hookAllMethods(bootCls, "bootMall", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (!mallBooted.get() && param.args != null && param.args.length > 0 && param.args[0] != null) {
                        savedMallContext = param.args[0];
                        HookEntry.log("Deferred bootMall at startup");
                        param.setResult(unit);
                    }
                }
            });
        } catch (Throwable t) {
            HookEntry.logError("BootsStrapKt hook failed", t);
        }

        // 2. 禁用 WebView 内核强更与异步预热 (避免启动拉起 :web 和 2 个 Chromium 沙盒进程)
        try {
            Class<?> entryPointCls = XposedHelpers.findClass("com.bilibili.lib.performance.EntryPointKt", cl);
            String[] falseFlags = {
                    "getWebViewKernelUpgradeEnable",
                    "getWebViewKernelUpgradeConfigEnable",
                    "getWebViewUiForceWait",
                    "getWebViewUiForceWaitConfigEnable",
                    "getWebViewKernelSelfCheckEnable"
            };
            for (String f : falseFlags) {
                XposedBridge.hookAllMethods(entryPointCls, f, XC_MethodReplacement.returnConstant(Boolean.FALSE));
            }
        } catch (Throwable t) {
            HookEntry.logError("EntryPointKt WebView flags failed", t);
        }

        hookReturnUnitByClass(cl, "com.bilibili.gripper.InitWebViewKernelUpgradeKt", "startWebViewKernelUpgrade", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.InitWebViewKernelUpgradeKt", "startForcedWebViewKernelUpgrade", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.WebViewStartUpOptKt", "startUpWebViewAfterKernelHook", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.bwebview.InitWebviewOfflineKt", "updateWebviewOfflineRules", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.bwebview.PreGetCookieManagerKt", "preGetCookieManager", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.bwebview.PreGetCookieManagerKt", "preGetCookieManagerProvider", unit);

        // 3. 禁用小游戏 / 小程序预热 (flash.*)
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.miniruntime.PreheatMiniRuntimeXKt", "preheatMiniRuntimeX", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.game.watchandplay.RestoreMiniGameWidgetOnStartupKt", "restoreMiniGameWidgetOnStartup", unit);
        hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.storage.InitFlashStorageKt", "initFlashStorage", unit);
    }

    /**
     * 当用户点击会员购路由或 Tab 时触发一次真正的 mall 初始化。
     */
    public static void ensureMallBooted() {
        if (mallBooted.get()) {
            return;
        }
        ClassLoader cl = hostClassLoader;
        if (cl == null || !mallBooted.compareAndSet(false, true)) {
            return;
        }
        try {
            Object ctx = savedMallContext;
            if (ctx != null) {
                Application app = (Application) XposedHelpers.callMethod(ctx, "getApp");
                String proc = (String) XposedHelpers.callMethod(ctx, "getProcessName");
                Class<?> blRouterCls = XposedHelpers.findClass("com.bilibili.lib.blrouter.BLRouter", cl);
                Object routerInstance = XposedHelpers.getStaticObjectField(blRouterCls, "INSTANCE");
                Class<?> bootsStrapKt = XposedHelpers.findClass("com.bilibili.gripper.bootstrap.BootsStrapKt", cl);
                Object map = XposedHelpers.callStaticMethod(bootsStrapKt, "a", routerInstance);
                Object mallBoot = map != null ? XposedHelpers.callMethod(map, "get", "mall") : null;
                if (mallBoot != null) {
                    XposedHelpers.callMethod(mallBoot, "bootInProcess", app, proc);
                    HookEntry.log("Lazy-booted mall module on demand");
                }
            }
        } catch (Throwable t) {
            HookEntry.logError("ensureMallBooted failed", t);
        }
    }

    private static void hookReturnUnitByClass(ClassLoader cl, String className, String methodName, Object unit) {
        try {
            Class<?> cls = XposedHelpers.findClass(className, cl);
            hookReturnUnit(cls, methodName, unit);
        } catch (Throwable t) {
            HookEntry.logError("Class hook failed: " + className + "#" + methodName, t);
        }
    }

    private static void hookReturnUnit(Class<?> cls, String methodName, final Object unit) {
        try {
            Method[] methods = cls.getDeclaredMethods();
            for (final Method m : methods) {
                if (m.getName().equals(methodName)) {
                    final Class<?> rt = m.getReturnType();
                    if (rt != void.class && (unit == null || !rt.isAssignableFrom(unit.getClass()))) {
                        HookEntry.log("Skip hookReturnUnit for incompatible returnType " + rt.getName() + " on " + methodName);
                        continue;
                    }
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            param.setResult(rt == void.class ? null : unit);
                        }
                    });
                }
            }
        } catch (Throwable t) {
            HookEntry.logError("hookReturnUnit failed: " + cls.getName() + "#" + methodName, t);
        }
    }
}
