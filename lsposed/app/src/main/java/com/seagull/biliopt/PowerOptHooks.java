package com.seagull.biliopt;

import android.content.ComponentName;
import android.content.ContextWrapper;
import android.content.Intent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class PowerOptHooks {
    private static final Set<String> BLOCKED_SERVICES = new HashSet<>(Arrays.asList(
            "com.bilibili.ad.core.apkdownload.ADDownloadService",
            "com.bilibili.game.service.DownloadService",
            "com.bilibili.game.service.filedownload.FileDownloadServiceV2",
            "com.bilibili.lib.fasthybrid.SmallAppService",
            "com.bilibili.lib.fasthybrid.SmallAppService$InnerService",
            "com.bilibili.gripper.memmonitor.RestartJobService"
    ));

    private PowerOptHooks() {}

    public static void install(ClassLoader cl, String processName, OptConfig cfg) {
        Object unit = StartupOptHooks.getUnitInstance(cl);

        if (cfg.disableStackDumper) {
            try {
                Class<?> dumperCls = XposedHelpers.findClass("com.bilibili.lib.performance.StackTraceDumper", cl);
                hookPrimitiveSafeNoop(dumperCls, "scheduleStackTraceDump");
                hookPrimitiveSafeNoop(dumperCls, "reportExceptionFiles");
                hookPrimitiveSafeNoop(dumperCls, "reportStackTraceFiles");
            } catch (Throwable t) {
                HookEntry.logError("StackTraceDumper hook failed", t);
            }
        }

        if (cfg.disableBgMonitor) {
            try {
                Class<?> trackerCls = XposedHelpers.findClass("com.bilibili.gripper.memmonitor.AppStateTracker", cl);
                XposedBridge.hookAllMethods(trackerCls, "a", XC_MethodReplacement.DO_NOTHING);
                XposedBridge.hookAllMethods(trackerCls, "c", XC_MethodReplacement.DO_NOTHING);
            } catch (Throwable t) {
                HookEntry.logError("AppStateTracker hook failed", t);
            }
        }

        if (cfg.disableTelemetry) {
            try {
                Class<?> dauCls = XposedHelpers.findClass("com.bilibili.gripper.container.dau.a", cl);
                XposedBridge.hookAllMethods(dauCls, "initDauMain", XC_MethodReplacement.returnConstant(unit));
            } catch (Throwable t) {
                HookEntry.logError("initDauMain hook failed", t);
            }
            try {
                Class<?> subCls = XposedHelpers.findClass("com.bilibili.gripper.growth.AppMarketSubContractKt", cl);
                XposedBridge.hookAllMethods(subCls, "reportSubContract", XC_MethodReplacement.DO_NOTHING);
            } catch (Throwable t) {
                HookEntry.logError("reportSubContract hook failed", t);
            }
            try {
                Class<?> miuiReportCls = XposedHelpers.findClassIfExists("com.xiaomi.PerfMetrics", cl);
                if (miuiReportCls != null) {
                    XposedBridge.hookAllMethods(miuiReportCls, "report", XC_MethodReplacement.DO_NOTHING);
                }
            } catch (Throwable ignored) {}
        }

        if (cfg.blockBgServices) {
            try {
                XC_MethodHook serviceBlocker = new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args != null && param.args.length > 0 && param.args[0] instanceof Intent) {
                            Intent intent = (Intent) param.args[0];
                            ComponentName cn = intent.getComponent();
                            if (cn != null && BLOCKED_SERVICES.contains(cn.getClassName())) {
                                HookEntry.log("Blocked service launch: " + cn.getClassName());
                                String methodName = param.method.getName();
                                if ("bindService".equals(methodName)) {
                                    param.setResult(Boolean.FALSE);
                                } else {
                                    param.setResult(null);
                                }
                            }
                        }
                    }
                };
                XposedBridge.hookAllMethods(ContextWrapper.class, "startService", serviceBlocker);
                XposedBridge.hookAllMethods(ContextWrapper.class, "startForegroundService", serviceBlocker);
                XposedBridge.hookAllMethods(ContextWrapper.class, "bindService", serviceBlocker);
            } catch (Throwable t) {
                HookEntry.logError("ContextWrapper service blocker failed", t);
            }
        }
    }

    private static void hookPrimitiveSafeNoop(Class<?> cls, String methodName) {
        for (java.lang.reflect.Method m : cls.getDeclaredMethods()) {
            if (!m.getName().equals(methodName)) continue;
            final Class<?> rt = m.getReturnType();
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (rt == void.class) {
                        param.setResult(null);
                    } else if (rt == int.class) {
                        param.setResult(0);
                    } else if (rt == long.class) {
                        param.setResult(0L);
                    } else if (rt == boolean.class) {
                        param.setResult(Boolean.FALSE);
                    } else {
                        param.setResult(null);
                    }
                }
            });
        }
    }
}
