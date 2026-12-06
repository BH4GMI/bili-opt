package com.seagull.biliopt;

import android.net.Uri;
import java.util.regex.Pattern;

public final class StoryRemovalHooks {
    private static final Pattern VIDEO_ID = Pattern.compile("(?i)(?:av)?[1-9][0-9]*|BV[0-9A-Za-z]{10}");

    private StoryRemovalHooks() {}

    public static void install(ClassLoader cl, OptConfig cfg) {
        if (cfg.hideStoryTopLeft) {
            hookTopLeftTab(cl, "tv.danmaku.bili.ui.main2.basic.story.a", "a");
            hookTopLeftTab(cl, "tv.danmaku.bili.home.components.topbar.topLeft.a", "a");
        }

        if (cfg.hideStoryPlayerBtn) {
            try {
                Class<?> entranceProto = XpCompat.findClass("com.bapis.bilibili.mall.tab3.viewunite.v1.StoryEntrance", cl);
                XpCompat.hookAllMethods(entranceProto, "getPlayStory", XpCompat.MethodReplacement.returnConstant(Boolean.FALSE));
                XpCompat.hookAllMethods(entranceProto, "getArcPlayStory", XpCompat.MethodReplacement.returnConstant(Boolean.FALSE));
            } catch (Throwable t) {
                HookEntry.logError("StoryEntrance proto hook failed", t);
            }

            try {
                Class<?> visibleFlow = XpCompat.findClass(
                        "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService$verticalStoryVisibleBaseFlow$1", cl);
                XpCompat.hookAllMethods(visibleFlow, "invokeSuspend", XpCompat.MethodReplacement.returnConstant(Boolean.FALSE));
            } catch (Throwable t) {
                HookEntry.logError("StoryEntranceService flow hook failed", t);
            }
        }

        if (cfg.hideStoryPlayerBtn) {
            hideStoryControls(cl);
        }

        if (cfg.rewriteVerticalAv) {
            try {
                Class<?> basicItemCls = XpCompat.findClass("com.bilibili.pegasus.api.model.BasicIndexItem", cl);
                XpCompat.findAndHookMethod(basicItemCls, "getUri", new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        String url = (String) param.getResult();
                        if (url == null || !"vertical_av".equals(
                                XpCompat.getObjectField(param.thisObject, "goTo"))) return;
                        Uri uri = Uri.parse(url);
                        if (!isStoryUri(uri)) return;
                        String id = findVideoId(uri, null);
                        if (id == null) return;
                        Uri target = uri.buildUpon().scheme("bilibili").authority("video")
                                .path("/" + id.replaceFirst("(?i)^av", "")).build();
                        param.setResult(target.toString());
                    }
                });
            } catch (Throwable t) {
                HookEntry.logError("BasicIndexItem vertical_av hook failed", t);
            }
        }

        if (cfg.lazyMall || cfg.redirectStoryRoute) {
            installRouterHook(cl, cfg);
        }
        if (cfg.redirectStoryRoute) {
            installStoryInterceptor(cl);
        }
    }

    private static void hideStoryControls(ClassLoader cl) {
        try {
            Class<?> service = XpCompat.findClass(
                    "com.bilibili.ship.theseus2.united.page.story.StoryEntranceService", cl);
            String modifier = "androidx.compose.ui.Modifier";
            String composer = "androidx.compose.runtime.Composer";
            XpCompat.findAndHookMethod(service, "a", String.class, String.class,
                    service.getName() + "$StoryControlSource", "kotlin.jvm.functions.Function1",
                    boolean.class, modifier, composer, int.class, XpCompat.MethodReplacement.DO_NOTHING);
            XpCompat.findAndHookMethod(service, "b", modifier, composer, int.class,
                    XpCompat.MethodReplacement.DO_NOTHING);
        } catch (Throwable t) {
            HookEntry.logError("Story Compose controls hook failed", t);
        }
    }

    private static void installRouterHook(ClassLoader cl, OptConfig cfg) {
        try {
            Class<?> router = XpCompat.findClass("com.bilibili.lib.blrouter.BLRouter", cl);
            XpCompat.findAndHookMethod(router, "newCall",
                    "com.bilibili.lib.blrouter.RouteRequest", android.content.Context.class,
                    "androidx.fragment.app.Fragment", "com.bilibili.lib.blrouter.RequestMode",
                    boolean.class, new XpCompat.MethodHook() {
                        @Override
                        protected void beforeHookedMethod(XpCompat.MethodParam param) {
                            Object request = param.args[0];
                            Uri uri = (Uri) XpCompat.callMethod(request, "getTargetUri");
                            if (uri == null) return;
                            String host = uri.getHost();
                            if (cfg.lazyMall && (("bilibili".equals(uri.getScheme()) && "mall".equals(host))
                                    || "mall.bilibili.com".equals(host))) {
                                StartupOptHooks.ensureMallBooted();
                            }
                            if (!cfg.redirectStoryRoute || !isStoryUri(uri)) return;

                            param.args[0] = buildStoryReplacement(request, uri);
                        }
                    });
        } catch (Throwable t) {
            HookEntry.logError("Story and mall router hook failed", t);
        }
    }

    private static void installStoryInterceptor(ClassLoader cl) {
        try {
            Class<?> requestKt = XpCompat.findClass("com.bilibili.lib.blrouter.RouteRequestKt", cl);
            XpCompat.findAndHookMethod("t3o2", cl, "intercept",
                    "com.bilibili.lib.blrouter.RouteInterceptor$Chain", new XpCompat.MethodHook() {
                        @Override
                        protected void beforeHookedMethod(XpCompat.MethodParam param) {
                            Object request = XpCompat.callMethod(param.args[0], "getRequest");
                            Uri uri = (Uri) XpCompat.callMethod(request, "getTargetUri");
                            if (uri == null || !isStoryUri(uri)) return;
                            Object replacement = buildStoryReplacement(request, uri);
                            param.setResult(XpCompat.callStaticMethod(requestKt,
                                    "redirectTo", request, replacement));
                        }
                    });
        } catch (Throwable t) {
            HookEntry.logError("Story interceptor hook failed", t);
        }
    }

    private static Object buildStoryReplacement(Object request, Uri uri) {
        Object extras = XpCompat.callMethod(request, "getExtras");
        String id = findVideoId(uri, extras);
        Object builder = XpCompat.callMethod(request, "newBuilder");
        Uri target = id == null ? Uri.parse("bilibili://bili_opt_disabled_story")
                : uri.buildUpon().scheme("bilibili").authority("united_video").build();
        XpCompat.callMethod(builder, "setTargetUri", target);
        if (id != null) {
            Object mutable = XpCompat.callMethod(builder, "getExtras");
            boolean bvid = id.regionMatches(true, 0, "BV", 0, 2);
            String value = bvid ? "BV" + id.substring(2) : id.replaceFirst("(?i)^av", "");
            XpCompat.callMethod(mutable, "put", bvid ? "bvid" : "aid", value);
        }
        HookEntry.log("Story route " + uri.getHost() + (id == null ? " suppressed" : " redirected"));
        return XpCompat.callMethod(builder, "build");
    }

    private static boolean isStoryUri(Uri uri) {
        String host = uri.getHost();
        return ("bilibili".equals(uri.getScheme()) || "experimental-bilibili".equals(uri.getScheme()))
                && ("story".equals(host)
                || "story_translucent".equals(host) || "story_shortcut".equals(host));
    }

    private static String findVideoId(Uri uri, Object extras) {
        for (String key : new String[]{"bvid", "aid", "id", "avid", "param"}) {
            String id = uri.getQueryParameter(key);
            if (validVideoId(id)) return id;
        }
        if (!uri.getPathSegments().isEmpty()) {
            String id = uri.getPathSegments().get(0);
            if (validVideoId(id)) return id;
        }
        if (extras != null) {
            for (String key : new String[]{"bvid", "aid", "id", "avid", "param"}) {
                String id = (String) XpCompat.callMethod(extras, "get", key);
                if (validVideoId(id)) return id;
            }
        }
        return null;
    }

    private static boolean validVideoId(String id) {
        return id != null && VIDEO_ID.matcher(id).matches();
    }

    private static void hookTopLeftTab(ClassLoader cl, String className, String methodName) {
        try {
            Class<?> cls = XpCompat.findClass(className, cl);
            Class<?> tabEnum = XpCompat.findClass("com.bilibili.homepage.HomeSideCenterTab", cl);
            final Object storyEnum = XpCompat.getStaticObjectField(tabEnum, "STORY");
            final Object mineEnum = XpCompat.getStaticObjectField(tabEnum, "MINE");
            XpCompat.hookAllMethods(cls, methodName, new XpCompat.MethodHook() {
                @Override
                protected void afterHookedMethod(XpCompat.MethodParam param) {
                    if (param.getResult() == storyEnum) {
                        param.setResult(mineEnum);
                    }
                }
            });
        } catch (Throwable t) {
            HookEntry.logError("TopLeftTab hook failed: " + className, t);
        }
    }

}
