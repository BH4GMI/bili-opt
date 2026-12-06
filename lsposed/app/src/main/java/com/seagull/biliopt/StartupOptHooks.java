package com.seagull.biliopt;

import android.app.Application;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StartupOptHooks {
    private static volatile Object savedMallContext = null;
    private static final AtomicBoolean mallBooted = new AtomicBoolean(false);
    private static volatile ClassLoader hostClassLoader = null;

    private StartupOptHooks() {}

    public static Object getUnitInstance(ClassLoader cl) {
        try {
            Class<?> unitCls = XpCompat.findClass("kotlin.Unit", cl);
            return XpCompat.getStaticObjectField(unitCls, "INSTANCE");
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void install(ClassLoader cl, String processName, OptConfig cfg) {
        hostClassLoader = cl;
        Object unit = getUnitInstance(cl);

        List<String> skipBootMethods = new ArrayList<>();
        if (cfg.skipAdModule) skipBootMethods.add("bootAd");
        if (cfg.skipGameCenter) {
            skipBootMethods.add("bootGameCenter");
            skipBootMethods.add("bootSmallApp");
        }
        if (cfg.skipLive) {
            skipBootMethods.add("bootLive");
            skipBootMethods.add("bootLiveHome");
            skipBootMethods.add("bootLiveStreaming");
        }
        if (cfg.skipPugv) skipBootMethods.add("bootPUGV");
        if (cfg.skipBangumi) skipBootMethods.add("bootBangumi");
        if (cfg.skipColumn) skipBootMethods.add("bootColumn");
        if (cfg.skipDynamic) {
            skipBootMethods.add("bootDynamicView");
            skipBootMethods.add("bootDynamicView2");
            skipBootMethods.add("bootFollowing");
        }
        if (cfg.skipMusic) skipBootMethods.add("bootMusic");
        if (cfg.skipMiuiRelay) skipBootMethods.add("bootMiuiRelay");

        try {
            Class<?> bootCls = XpCompat.findClass("com.bilibili.gripper.bootstrap.BootsStrapKt", cl);
            for (String m : skipBootMethods) {
                hookReturnUnit(bootCls, m, unit);
            }
            if (cfg.lazyMall) {
                XpCompat.hookAllMethods(bootCls, "bootMall", new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
                        if (!mallBooted.get() && param.args != null && param.args.length > 0 && param.args[0] != null) {
                            savedMallContext = param.args[0];
                            HookEntry.log("Deferred bootMall at startup");
                            param.setResult(unit);
                        }
                    }
                });
            }
        } catch (Throwable t) {
            HookEntry.logError("BootsStrapKt hook failed", t);
        }

        if (cfg.disableWebViewPreheat) {
            try {
                Class<?> entryPointCls = XpCompat.findClass("com.bilibili.lib.performance.EntryPointKt", cl);
                String[] falseFlags = {
                        "getWebViewKernelUpgradeEnable",
                        "getWebViewKernelUpgradeConfigEnable",
                        "getWebViewUiForceWait",
                        "getWebViewUiForceWaitConfigEnable",
                        "getWebViewKernelSelfCheckEnable"
                };
                for (String f : falseFlags) {
                    XpCompat.hookAllMethods(entryPointCls, f, XpCompat.MethodReplacement.returnConstant(Boolean.FALSE));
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
        }

        if (cfg.skipGameCenter) {
            hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.miniruntime.PreheatMiniRuntimeXKt", "preheatMiniRuntimeX", unit);
            hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.game.watchandplay.RestoreMiniGameWidgetOnStartupKt", "restoreMiniGameWidgetOnStartup", unit);
            hookReturnUnitByClass(cl, "com.bilibili.gripper.container.flash.storage.InitFlashStorageKt", "initFlashStorage", unit);
        }
    }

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
                Application app = (Application) XpCompat.callMethod(ctx, "getApp");
                String proc = (String) XpCompat.callMethod(ctx, "getProcessName");
                Class<?> blRouterCls = XpCompat.findClass("com.bilibili.lib.blrouter.BLRouter", cl);
                Object routerInstance = XpCompat.getStaticObjectField(blRouterCls, "INSTANCE");
                Class<?> bootsStrapKt = XpCompat.findClass("com.bilibili.gripper.bootstrap.BootsStrapKt", cl);
                Object map = XpCompat.callStaticMethod(bootsStrapKt, "a", routerInstance);
                Object mallBoot = map != null ? XpCompat.callMethod(map, "get", "mall") : null;
                if (mallBoot != null) {
                    XpCompat.callMethod(mallBoot, "bootInProcess", app, proc);
                    HookEntry.log("Lazy-booted mall module on demand");
                }
            }
        } catch (Throwable t) {
            HookEntry.logError("ensureMallBooted failed", t);
        }
    }

    private static void hookReturnUnitByClass(ClassLoader cl, String className, String methodName, Object unit) {
        try {
            Class<?> cls = XpCompat.findClass(className, cl);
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
                    XpCompat.hookMethod(m, new XpCompat.MethodHook() {
                        @Override
                        protected void beforeHookedMethod(XpCompat.MethodParam param) {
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
