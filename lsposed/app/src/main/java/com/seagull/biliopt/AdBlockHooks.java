package com.seagull.biliopt;

import android.view.View;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;

public final class AdBlockHooks {
    private AdBlockHooks() {}

    public static void install(ClassLoader cl, OptConfig cfg) {
        if (!cfg.blockAds) {
            return;
        }
        try {
            Class<?> splashExt = XposedHelpers.findClassIfExists(
                    "tv.danmaku.bili.ui.splash.MainActivitySplashComponentExtKt", cl);
            if (splashExt != null) {
                XposedBridge.hookAllMethods(splashExt, "a", XC_MethodReplacement.returnConstant(null));
            }
        } catch (Throwable t) {
            HookEntry.logError("Splash ad hook failed", t);
        }

        try {
            Class<?> pausedCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.pausedpage.VDPausedPage", cl);
            XposedBridge.hookAllMethods(pausedCls, "requestPausedPage", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable t) {
            HookEntry.logError("VDPausedPage hook failed", t);
        }

        try {
            Class<?> relateAdCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.relate.VideoRelateAdViewFactory", cl);
            XposedBridge.hookAllMethods(relateAdCls, "createView", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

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
