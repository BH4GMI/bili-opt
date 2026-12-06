package com.seagull.biliopt;

import android.view.View;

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
            Class<?> splashExt = XpCompat.findClassIfExists(
                    "tv.danmaku.bili.MainActivitySplashComponentExtKt", cl);
            if (splashExt != null) {
                XpCompat.findAndHookMethod(splashExt, "a", "tv.danmaku.bili.MainActivityV2",
                        XpCompat.MethodReplacement.returnConstant(null));
            }
        } catch (Throwable t) {
            HookEntry.logError("Splash ad hook failed", t);
        }

        try {
            XpCompat.findAndHookMethod("com.bilibili.lib.dd.DeviceDecision", cl,
                    "getBoolean", String.class, boolean.class, new XpCompat.MethodHook() {
                        @Override
                        protected void beforeHookedMethod(XpCompat.MethodParam param) {
                            if ("dd_splash_business_use_cmp_exp".equals(param.args[0])) {
                                param.setResult(false);
                            }
                        }
                    });
        } catch (Throwable t) {
            HookEntry.logError("Splash experiment hook failed", t);
        }

        try {
            Class<?> pausedCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.videodetail.pausedpage.VDPausedPage", cl);
            XpCompat.hookAllMethods(pausedCls, "requestPausedPage", XpCompat.MethodReplacement.returnConstant(null));
        } catch (Throwable t) {
            HookEntry.logError("VDPausedPage hook failed", t);
        }

        try {
            XpCompat.findAndHookMethod(
                    "com.bilibili.ship.theseus.united.page.pausedpage.PausedPageService", cl,
                    "h0", "com.bilibili.ship.theseus.united.page.pausedpage.PausedPageService$PauseTriggerSource",
                    XpCompat.MethodReplacement.DO_NOTHING);
        } catch (Throwable t) {
            HookEntry.logError("Unified pause-ad flow hook failed", t);
        }

        try {
            Class<?> relateAdCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.videodetail.relate.VideoRelateAdViewFactory", cl);
            XpCompat.hookAllMethods(relateAdCls, "createView", XpCompat.MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> adLiveCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.liveroom.card.ui.brand.AdLiveCardServiceImpl", cl);
            XpCompat.hookAllMethods(adLiveCls, "getLiveAdBigCardInfo", XpCompat.MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> gameLiveCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.liveroom.card.ui.game.bigcard.GameLiveCardServiceImpl", cl);
            XpCompat.hookAllMethods(gameLiveCls, "requestGameCardInfo", XpCompat.MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> opContainer = XpCompat.findClass(
                    "com.bilibili.bililive.room.ui.roomv3.operating4.ui.LiveRoomOperationContainer", cl);
            XpCompat.hookAllMethods(opContainer, "setVisibility", new XpCompat.MethodHook() {
                @Override
                protected void beforeHookedMethod(XpCompat.MethodParam param) {
                    if (param.args != null && param.args.length > 0 && (int) param.args[0] != View.GONE) {
                        param.args[0] = View.GONE;
                    }
                }
            });
        } catch (Throwable ignored) {}

        try {
            Class<?> plantCls = XpCompat.findClass("com.bilibili.ad.adview.nonstand.plantseeds.PlantSeedsSection", cl);
            XpCompat.hookAllMethods(plantCls, "getView", XpCompat.MethodReplacement.returnConstant(null));
        } catch (Throwable ignored) {}

        try {
            Class<?> commentAdCls = XpCompat.findClass("com.bilibili.ad.adview.comment.AdCommentAbility", cl);
            XpCompat.hookAllMethods(commentAdCls, "reportAdShow", XpCompat.MethodReplacement.DO_NOTHING);
        } catch (Throwable ignored) {}
    }

    private static void blockUnderPlayerAds(ClassLoader cl) {
        // 9.22.0 implementation of IAdUnderPlayer (n00.p$e in 9.5.0).
        hookAllReturnConstant(cl, "wcw0$e", null, "getUpperAdView", "getUpperHDView", "getUpperNestView");
    }

    private static void blockModernAdDanmaku(ClassLoader cl) {
        try {
            Class<?> helperCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.videodetail.danmakuv2.a", cl);
            Class<?> reportParamsCls = XpCompat.findClass(
                    "tv.danmaku.biliplayerv2.service.Video$ReportCommonParams", cl);
            Class<?> callbackCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.videodetail.danmakuv2.a$a", cl);
            Class<?> dmAdvertCls = XpCompat.findClass(
                    "com.bilibili.adcommon.data.model.DmAdvert", cl);
            final java.lang.reflect.Method noAdState = helperCls.getDeclaredMethod("f", dmAdvertCls);
            noAdState.setAccessible(true);

            XpCompat.findAndHookMethod(helperCls, "d", reportParamsCls, callbackCls, new XpCompat.MethodHook() {
                @Override
                protected void beforeHookedMethod(XpCompat.MethodParam param) {
                    try {
                        noAdState.invoke(param.thisObject, new Object[]{null});
                    } catch (Throwable ignored) {}
                    param.setResult(null);
                }
            });
            XpCompat.findAndHookMethod(helperCls, "f", dmAdvertCls, new XpCompat.MethodHook() {
                @Override
                protected void beforeHookedMethod(XpCompat.MethodParam param) {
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
            XpCompat.findAndHookMethod(
                    "com.bilibili.ship.theseus.ugc.endpage.relatedrecommand.cm.UGCEndPageCMRelatedComponentsTransformer",
                    cl, "b", "com.bapis.bilibili.app.viewunite.common.RelateCard", boolean.class,
                    XpCompat.MethodReplacement.returnConstant(Boolean.FALSE));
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
            Class<?> goldBoxCls = XpCompat.findClass("com.bilibili.bililive.operation.biz.LiveGoldBoxView", cl);
            XpCompat.hookAllMethods(goldBoxCls, "onViewBind", new XpCompat.MethodHook() {
                @Override
                protected void beforeHookedMethod(XpCompat.MethodParam param) {
                    param.setResult(null);
                    try {
                        Object v = XpCompat.callMethod(param.thisObject, "getView");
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
            Class<?> mgrCls = XpCompat.findClass(
                    "com.bilibili.ad.adview.comment.component.AdCommentComponentManager", cl);
            Class<?> passedCls = XpCompat.findClass(
                    "com.bilibili.gripper.api.ad.biz.comment.component.CommentComponentVerifyResult$Passed", cl);
            Object passed = XpCompat.getStaticObjectField(passedCls, "INSTANCE");
            Class<?> insertResultCls = XpCompat.findClass(
                    "com.bilibili.gripper.api.ad.biz.comment.component.CommentComponentInsertResult$Result", cl);
            Object emptyInsert = XpCompat.newInstance(insertResultCls, new java.util.ArrayList<>());

            XpCompat.hookAllMethods(mgrCls, "verifyCommentContent",
                    XpCompat.MethodReplacement.returnConstant(passed));
            XpCompat.hookAllMethods(mgrCls, "insertCommentComponent",
                    XpCompat.MethodReplacement.returnConstant(emptyInsert));
        } catch (Throwable t) {
            HookEntry.logError("Comment component hook failed", t);
        }
    }

    private static void hookAllReturnConstant(ClassLoader cl, String className, Object value, String... methods) {
        try {
            Class<?> cls = XpCompat.findClass(className, cl);
            for (String method : methods) {
                if (XpCompat.hookAllMethods(cls, method, XpCompat.MethodReplacement.returnConstant(value)).isEmpty()) {
                    HookEntry.log("Method missing: " + className + "." + method);
                }
            }
        } catch (Throwable t) {
            HookEntry.logError("Hook failed for " + className, t);
        }
    }
}
