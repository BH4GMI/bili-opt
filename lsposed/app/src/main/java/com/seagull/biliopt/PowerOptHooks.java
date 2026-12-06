package com.seagull.biliopt;

import android.content.ComponentName;
import android.content.ContextWrapper;
import android.content.Intent;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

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
                Class<?> dumperCls = XpCompat.findClass("com.bilibili.lib.performance.StackTraceDumper", cl);
                hookPrimitiveSafeNoop(dumperCls, "scheduleStackTraceDump");
                hookPrimitiveSafeNoop(dumperCls, "reportExceptionFiles");
                hookPrimitiveSafeNoop(dumperCls, "reportStackTraceFiles");
            } catch (Throwable t) {
                HookEntry.logError("StackTraceDumper hook failed", t);
            }
        }

        if (cfg.disableBgMonitor) {
            try {
                Class<?> trackerCls = XpCompat.findClass("com.bilibili.gripper.memmonitor.AppStateTracker", cl);
                XpCompat.hookAllMethods(trackerCls, "a", XpCompat.MethodReplacement.DO_NOTHING);
                XpCompat.hookAllMethods(trackerCls, "c", XpCompat.MethodReplacement.DO_NOTHING);
            } catch (Throwable t) {
                HookEntry.logError("AppStateTracker hook failed", t);
            }
        }

        if (cfg.disableTelemetry) {
            try {
                Class<?> dauCls = XpCompat.findClass("com.bilibili.gripper.container.dau.a", cl);
                XpCompat.hookAllMethods(dauCls, "initDauMain", XpCompat.MethodReplacement.returnConstant(unit));
            } catch (Throwable t) {
                HookEntry.logError("initDauMain hook failed", t);
            }
            try {
                Class<?> subCls = XpCompat.findClass("com.bilibili.gripper.growth.AppMarketSubContractKt", cl);
                XpCompat.hookAllMethods(subCls, "reportSubContract", XpCompat.MethodReplacement.DO_NOTHING);
            } catch (Throwable t) {
                HookEntry.logError("reportSubContract hook failed", t);
            }
            try {
                Class<?> miuiReportCls = XpCompat.findClassIfExists("com.xiaomi.PerfMetrics", cl);
                if (miuiReportCls != null) {
                    XpCompat.hookAllMethods(miuiReportCls, "report", XpCompat.MethodReplacement.DO_NOTHING);
                }
            } catch (Throwable ignored) {}
        }

        if (cfg.blockBgServices) {
            try {
                XpCompat.MethodHook serviceBlocker = new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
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
                XpCompat.hookAllMethods(ContextWrapper.class, "startService", serviceBlocker);
                XpCompat.hookAllMethods(ContextWrapper.class, "startForegroundService", serviceBlocker);
                XpCompat.hookAllMethods(ContextWrapper.class, "bindService", serviceBlocker);
            } catch (Throwable t) {
                HookEntry.logError("ContextWrapper service blocker failed", t);
            }
        }
    }

    private static void hookPrimitiveSafeNoop(Class<?> cls, String methodName) {
        for (java.lang.reflect.Method m : cls.getDeclaredMethods()) {
            if (!m.getName().equals(methodName)) continue;
            final Class<?> rt = m.getReturnType();
            XpCompat.hookMethod(m, new XpCompat.MethodHook() {
                @Override
                protected void beforeHookedMethod(XpCompat.MethodParam param) {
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
