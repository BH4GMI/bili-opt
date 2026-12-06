package com.seagull.biliopt;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class StoryRemovalHooks {
    private static final Pattern STORY_AID_PATTERN = Pattern.compile("story(?:_translucent)?/(\\d+)");

    private StoryRemovalHooks() {}

    public static void install(ClassLoader cl, OptConfig cfg) {
        if (cfg.hideStoryTopLeft) {
            hookTopLeftTab(cl, "tv.danmaku.bili.ui.main2.basic.story.a", "a");
            hookTopLeftTab(cl, "tv.danmaku.bili.home.components.topbar.topLeft.a", "a");
        }

        if (cfg.hideStoryPlayerBtn) {
            try {
                Class<?> entranceProto = XposedHelpers.findClass("com.bapis.bilibili.mall.tab3.viewunite.v1.StoryEntrance", cl);
                XposedBridge.hookAllMethods(entranceProto, "getPlayStory", XC_MethodReplacement.returnConstant(Boolean.FALSE));
                XposedBridge.hookAllMethods(entranceProto, "getArcPlayStory", XC_MethodReplacement.returnConstant(Boolean.FALSE));
            } catch (Throwable t) {
                HookEntry.logError("StoryEntrance proto hook failed", t);
            }

            try {
                Class<?> visibleFlow = XposedHelpers.findClass(
                        "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService$verticalStoryVisibleBaseFlow$1", cl);
                XposedBridge.hookAllMethods(visibleFlow, "invokeSuspend", XC_MethodReplacement.returnConstant(Boolean.FALSE));
            } catch (Throwable t) {
                HookEntry.logError("StoryEntranceService flow hook failed", t);
            }
        }

        if (cfg.rewriteVerticalAv) {
            try {
                Class<?> basicItemCls = XposedHelpers.findClass("com.bilibili.pegasus.api.model.BasicIndexItem", cl);
                XposedBridge.hookAllConstructors(basicItemCls, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        rewriteVerticalCard(param.thisObject);
                    }
                });
                XposedBridge.hookAllMethods(basicItemCls, "setGoTo", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args != null && param.args.length > 0 && "vertical_av".equals(param.args[0])) {
                            param.args[0] = "av";
                        }
                    }
                });
            } catch (Throwable t) {
                HookEntry.logError("BasicIndexItem vertical_av hook failed", t);
            }
        }

        if (cfg.lazyMall || cfg.redirectStoryRoute) {
            try {
                Class<?> blRouterCls = XposedHelpers.findClass("com.bilibili.lib.blrouter.BLRouter", cl);
                final boolean doMall = cfg.lazyMall;
                final boolean doStory = cfg.redirectStoryRoute;
                XposedBridge.hookAllMethods(blRouterCls, "newCall", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (param.args == null || param.args.length == 0 || param.args[0] == null) {
                            return;
                        }
                        Object routeRequest = param.args[0];
                        Uri uri = null;
                        try {
                            uri = (Uri) XposedHelpers.callMethod(routeRequest, "getUri");
                        } catch (Throwable ignored) {}
                        if (uri == null) {
                            return;
                        }
                        String s = uri.toString();
                        if (doMall && (s.contains("bilibili://mall") || s.contains("mall.bilibili.com"))) {
                            StartupOptHooks.ensureMallBooted();
                            return;
                        }
                        if (doStory && (s.contains("://story_shortcut") || s.contains("://story/") || s.contains("://story_translucent/"))) {
                            String aid = extractAid(s);
                            if (aid != null) {
                                Uri videoUri = Uri.parse("bilibili://video/" + aid);
                                try {
                                    XposedHelpers.setObjectField(routeRequest, "uri", videoUri);
                                    HookEntry.log("Redirected BLRouter story -> video/" + aid);
                                } catch (Throwable ignored) {}
                            } else {
                                HookEntry.log("Blocked story route: " + s);
                                try {
                                    XposedHelpers.setObjectField(routeRequest, "uri", Uri.parse("bilibili://blocked_story_noop"));
                                } catch (Throwable ignored) {}
                            }
                        }
                    }
                });
            } catch (Throwable t) {
                HookEntry.logError("BLRouter.newCall hook failed", t);
            }
        }

        if (cfg.redirectStoryRoute) {
            hookStoryActivityFallback(cl, "com.bilibili.video.story.StoryVideoActivity");
            hookStoryActivityFallback(cl, "com.bilibili.video.story.StoryTransparentActivity");
        }
    }

    private static void hookTopLeftTab(ClassLoader cl, String className, String methodName) {
        try {
            Class<?> cls = XposedHelpers.findClass(className, cl);
            Class<?> tabEnum = XposedHelpers.findClass("com.bilibili.homepage.HomeSideCenterTab", cl);
            final Object storyEnum = XposedHelpers.getStaticObjectField(tabEnum, "STORY");
            final Object mineEnum = XposedHelpers.getStaticObjectField(tabEnum, "MINE");
            XposedBridge.hookAllMethods(cls, methodName, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.getResult() == storyEnum) {
                        param.setResult(mineEnum);
                    }
                }
            });
        } catch (Throwable t) {
            HookEntry.logError("TopLeftTab hook failed: " + className, t);
        }
    }

    private static void rewriteVerticalCard(Object item) {
        if (item == null) return;
        try {
            Object goTo = XposedHelpers.getObjectField(item, "goTo");
            if ("vertical_av".equals(goTo)) {
                XposedHelpers.setObjectField(item, "goTo", "av");
                Object uri = XposedHelpers.getObjectField(item, "uri");
                if (uri instanceof String) {
                    String s = (String) uri;
                    String aid = extractAid(s);
                    if (aid != null) {
                        XposedHelpers.setObjectField(item, "uri", "bilibili://video/" + aid);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void hookStoryActivityFallback(ClassLoader cl, String activityClassName) {
        try {
            Class<?> actCls = XposedHelpers.findClass(activityClassName, cl);
            XposedBridge.hookAllMethods(actCls, "onCreate", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    Activity act = (Activity) param.thisObject;
                    Intent intent = act.getIntent();
                    String aid = extractAidFromIntent(intent);
                    if (aid != null) {
                        Intent videoIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("bilibili://video/" + aid));
                        videoIntent.setPackage(act.getPackageName());
                        try {
                            act.startActivity(videoIntent);
                            HookEntry.log("Fallback redirected " + activityClassName + " -> video/" + aid);
                        } catch (Throwable t) {
                            HookEntry.logError("Fallback video redirect failed", t);
                        }
                    } else {
                        HookEntry.log("Closed Story activity without aid: " + activityClassName);
                    }
                    act.finish();
                    act.overridePendingTransition(0, 0);
                }
            });
        } catch (Throwable t) {
            HookEntry.logError("StoryActivity fallback hook failed: " + activityClassName, t);
        }
    }

    private static String extractAid(String s) {
        if (s == null) return null;
        Matcher m = STORY_AID_PATTERN.matcher(s);
        return m.find() ? m.group(1) : null;
    }

    private static String extractAidFromIntent(Intent intent) {
        if (intent == null) return null;
        Uri data = intent.getData();
        if (data != null) {
            String aid = extractAid(data.toString());
            if (aid != null) return aid;
        }
        Bundle extras = intent.getExtras();
        if (extras != null) {
            for (String key : new String[]{"aid", "avid", "id", "param"}) {
                Object v = extras.get(key);
                if (v != null) {
                    String vs = String.valueOf(v);
                    if (vs.matches("\\d+")) {
                        return vs;
                    }
                }
            }
        }
        return null;
    }
}
