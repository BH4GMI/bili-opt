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
        blockUnderPlayerAds(cl);
        blockModernAdDanmaku(cl);
        blockVideoPanel(cl);
        blockMerchandisePanel(cl);
        blockEndPageCm(cl);
        blockStoryAds(cl);
        blockFollowingAds(cl);
        blockPegasusProtoAds(cl);
        blockSpaceAdEntrance(cl);
        blockLiveExtras(cl);
        blockCommentComponent(cl);

        try {
            Class<?> splashExt = XposedHelpers.findClassIfExists(
                    "tv.danmaku.bili.MainActivitySplashComponentExtKt", cl);
            if (splashExt != null) {
                XposedHelpers.findAndHookMethod(splashExt, "a", "tv.danmaku.bili.MainActivityV2",
                        XC_MethodReplacement.returnConstant(null));
            }
        } catch (Throwable t) {
            HookEntry.logError("Splash ad hook failed", t);
        }

        try {
            XposedHelpers.findAndHookMethod("com.bilibili.lib.dd.DeviceDecision", cl,
                    "getBoolean", String.class, boolean.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if ("dd_splash_business_use_cmp_exp".equals(param.args[0])) {
                                param.setResult(false);
                            }
                        }
                    });
        } catch (Throwable t) {
            HookEntry.logError("Splash experiment hook failed", t);
        }

        try {
            Class<?> pausedCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.pausedpage.VDPausedPage", cl);
            XposedBridge.hookAllMethods(pausedCls, "requestPausedPage", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable t) {
            HookEntry.logError("VDPausedPage hook failed", t);
        }

        try {
            XposedHelpers.findAndHookMethod(
                    "com.bilibili.ship.theseus.united.page.pausedpage.PausedPageService", cl,
                    "h0", "com.bilibili.ship.theseus.united.page.pausedpage.PausedPageService$PauseTriggerSource",
                    XC_MethodReplacement.DO_NOTHING);
        } catch (Throwable t) {
            HookEntry.logError("Unified pause-ad flow hook failed", t);
        }

        try {
            Class<?> relateAdCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.relate.VideoRelateAdViewFactory", cl);
            XposedBridge.hookAllMethods(relateAdCls, "createView", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> adLiveCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.liveroom.card.ui.brand.AdLiveCardServiceImpl", cl);
            XposedBridge.hookAllMethods(adLiveCls, "getLiveAdBigCardInfo", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> gameLiveCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.liveroom.card.ui.game.bigcard.GameLiveCardServiceImpl", cl);
            XposedBridge.hookAllMethods(gameLiveCls, "requestGameCardInfo", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> opContainer = XposedHelpers.findClass(
                    "com.bilibili.bililive.room.ui.roomv3.operating4.ui.LiveRoomOperationContainer", cl);
            XposedBridge.hookAllMethods(opContainer, "setVisibility", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0 && (int) param.args[0] != View.GONE) {
                        param.args[0] = View.GONE;
                    }
                }
            });
        } catch (Throwable ignored) {}

        try {
            Class<?> plantCls = XposedHelpers.findClass("com.bilibili.ad.adview.nonstand.plantseeds.PlantSeedsSection", cl);
            XposedBridge.hookAllMethods(plantCls, "getView", XC_MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> commentAdCls = XposedHelpers.findClass("com.bilibili.ad.adview.comment.AdCommentAbility", cl);
            XposedBridge.hookAllMethods(commentAdCls, "reportAdShow", XC_MethodReplacement.DO_NOTHING);
        } catch (Throwable ignored) {}
    }

    private static void blockUnderPlayerAds(ClassLoader cl) {
        // 9.22.0 implementation of IAdUnderPlayer (n00.p$e in 9.5.0).
        hookAllReturnConstant(cl, "wcw0$e", null, "getUpperAdView", "getUpperHDView", "getUpperNestView");
    }

    private static void blockModernAdDanmaku(ClassLoader cl) {
        try {
            Class<?> helperCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.danmakuv2.a", cl);
            Class<?> reportParamsCls = XposedHelpers.findClass(
                    "tv.danmaku.biliplayerv2.service.Video$ReportCommonParams", cl);
            Class<?> callbackCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.videodetail.danmakuv2.a$a", cl);
            Class<?> dmAdvertCls = XposedHelpers.findClass(
                    "com.bilibili.adcommon.data.model.DmAdvert", cl);
            final java.lang.reflect.Method noAdState = helperCls.getDeclaredMethod("f", dmAdvertCls);
            noAdState.setAccessible(true);

            XposedHelpers.findAndHookMethod(helperCls, "d", reportParamsCls, callbackCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    try {
                        noAdState.invoke(param.thisObject, new Object[]{null});
                    } catch (Throwable ignored) {}
                    param.setResult(null);
                }
            });
            XposedHelpers.findAndHookMethod(helperCls, "f", dmAdvertCls, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args[0] != null) {
                        param.args[0] = null;
                    }
                }
            });
        } catch (Throwable t) {
            HookEntry.logError("Modern ad danmaku hook failed", t);
        }
    }

    private static void blockVideoPanel(ClassLoader cl) {
        hookAllReturnConstant(cl, "com.bilibili.ad.adview.videodetail.panel.VideoDetailPanelHelper",
                Boolean.FALSE, "show");
    }

    private static void blockMerchandisePanel(ClassLoader cl) {
        // 9.22.0 implementation of IAdMerchandise (n00.p$a in 9.5.0).
        hookAllReturnConstant(cl, "wcw0$a", null, "getAdMerchandiseView");
        hookAllReturnConstant(cl, "com.bilibili.ad.adview.videodetail.merchandise.AdMerchandisePanelKt",
                null, "a", "b");
    }

    private static void blockEndPageCm(ClassLoader cl) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.bilibili.ship.theseus.ugc.endpage.relatedrecommand.cm.UGCEndPageCMRelatedComponentsTransformer",
                    cl, "b", "com.bapis.bilibili.app.viewunite.common.RelateCard", boolean.class,
                    XC_MethodReplacement.returnConstant(Boolean.FALSE));
        } catch (Throwable t) {
            HookEntry.logError("EndPage CM hook failed", t);
        }
    }

    private static void blockStoryAds(ClassLoader cl) {
        // 9.22.0 implementation of GAdStory (n00.n in 9.5.0).
        hookAllReturnConstant(cl, "ucw0", null, "createSection", "getStoryNatureCart");
    }

    private static void blockFollowingAds(ClassLoader cl) {
        // 9.22.0 implementation of GAdFollowing (n00.g in 9.5.0).
        hookAllReturnConstant(cl, "ncw0", null, "createAdSourceContentWrapper");
    }

    private static void blockPegasusProtoAds(ClassLoader cl) {
        // 9.22.0 implementation of GAdPegasus (n00.k in 9.5.0).
        hookAllReturnConstant(cl, "rcw0", Boolean.TRUE, "needInterceptor");
    }

    private static void blockSpaceAdEntrance(ClassLoader cl) {
        // 9.22.0 implementation of IAdShop (n00.m$a in 9.5.0).
        hookAllReturnConstant(cl, "tcw0$a", null, "getShowAdV2Entrance", "getShopAdV1EntranceView");
    }

    private static void blockLiveExtras(ClassLoader cl) {
        // 9.22.0 implementation of GAdLive (n00.h in 9.5.0).
        hookAllReturnConstant(cl, "ocw0", null,
                "getAdLiveEnterPriseBigCardSection", "getAdLiveInfo", "getLiveAdBigCardInfo");
        hookAllReturnConstant(cl, "com.bilibili.ad.adview.liveroom.card.api.AdLiveCardApiManager", null,
                "getAdLiveInfo", "getLiveAdBigCardInfo");
        try {
            Class<?> goldBoxCls = XposedHelpers.findClass("com.bilibili.bililive.operation.biz.LiveGoldBoxView", cl);
            XposedBridge.hookAllMethods(goldBoxCls, "onViewBind", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    param.setResult(null);
                    try {
                        Object v = XposedHelpers.callMethod(param.thisObject, "getView");
                        if (v instanceof View) ((View) v).setVisibility(View.GONE);
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
        hookAllReturnConstant(cl, "com.bilibili.bililive.room.biz.shopping.view.LiveRoomShoppingBubbleTextView",
                null, "c");
    }

    private static void blockCommentComponent(ClassLoader cl) {
        try {
            Class<?> mgrCls = XposedHelpers.findClass(
                    "com.bilibili.ad.adview.comment.component.AdCommentComponentManager", cl);
            Class<?> passedCls = XposedHelpers.findClass(
                    "com.bilibili.gripper.api.ad.biz.comment.component.CommentComponentVerifyResult$Passed", cl);
            Object passed = XposedHelpers.getStaticObjectField(passedCls, "INSTANCE");
            Class<?> insertResultCls = XposedHelpers.findClass(
                    "com.bilibili.gripper.api.ad.biz.comment.component.CommentComponentInsertResult$Result", cl);
            Object emptyInsert = XposedHelpers.newInstance(insertResultCls, new java.util.ArrayList<>());

            XposedBridge.hookAllMethods(mgrCls, "verifyCommentContent",
                    XC_MethodReplacement.returnConstant(passed));
            XposedBridge.hookAllMethods(mgrCls, "insertCommentComponent",
                    XC_MethodReplacement.returnConstant(emptyInsert));
        } catch (Throwable t) {
            HookEntry.logError("Comment component hook failed", t);
        }
    }

    private static void hookAllReturnConstant(ClassLoader cl, String className, Object value, String... methods) {
        try {
            Class<?> cls = XposedHelpers.findClass(className, cl);
            for (String method : methods) {
                if (XposedBridge.hookAllMethods(cls, method, XC_MethodReplacement.returnConstant(value)).isEmpty()) {
                    HookEntry.log("Method missing: " + className + "." + method);
                }
            }
        } catch (Throwable t) {
            HookEntry.logError("Hook failed for " + className, t);
        }
    }
}
