package com.seagull.biliopt;

import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class AdBlockHooks {
    private AdBlockHooks() {}

    public static void install(ClassLoader cl) {
        // 1. 开屏广告跳过
        try {
            Class<?> splashExt = XposedHelpers.findClassIfExists(
                    "tv.danmaku.bili.ui.splash.MainActivitySplashComponentExtKt", cl);
            if (splashExt != null) {
                XposedBridge.hookAllMethods(splashExt, "a", XC_MethodReplacement.returnConstant(null));
            }
        } catch (Throwable t) {
            HookEntry.logError("Splash ad hook failed", t);
        }

        // 2. 详情页暂停广告 (9.22.0 VDPausedPage.requestPausedPage -> null)
        try {
            Class<?> pausedCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.pausedpage.VDPausedPage", cl);
            XposedBridge.hookAllMethods(pausedCls, "requestPausedPage", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable t) {
            HookEntry.logError("VDPausedPage hook failed", t);
        }

        // 3. 详情页相关推荐广告
        try {
            Class<?> relateAdCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.relate.VideoRelateAdViewFactory", cl);
            XposedBridge.hookAllMethods(relateAdCls, "createView", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        // 4. 直播广告卡片 & 直播间运营容器
        try {
            Class<?> adLiveCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.live.AdLiveCardServiceImpl", cl);
            XposedBridge.hookAllMethods(adLiveCls, "getAdLiveInfo", XC_MethodReplacement.returnConstant(null));
            XposedBridge.hookAllMethods(adLiveCls, "getLiveAdBigCardInfo", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> gameLiveCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.live.GameLiveCardServiceImpl", cl);
            XposedBridge.hookAllMethods(gameLiveCls, "requestGameCardInfo", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> opContainer = XposedHelpers.findClass(
                    "com.bilibili.bililive.room.ui.operation.LiveRoomOperationContainer", cl);
            XposedBridge.hookAllMethods(opContainer, "setVisibility", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0) {
                        param.args[0] = View.GONE;
                    }
                }
            });
        } catch (Throwable ignored) {}

        // 5. 种草浮层 & 评论广告展示上报禁用
        try {
            Class<?> plantCls = XposedHelpers.findClass("com.bilibili.ad.adview.videodetail.plantseeds.PlantSeedsSection", cl);
            XposedBridge.hookAllMethods(plantCls, "getView", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> commentAdCls = XposedHelpers.findClass("com.bilibili.ad.adview.comment.AdCommentAbility", cl);
            XposedBridge.hookAllMethods(commentAdCls, "reportAdShow", XC_MethodReplacement.DO_NOTHING);
        } catch (Throwable ignored) {}
    }
}
