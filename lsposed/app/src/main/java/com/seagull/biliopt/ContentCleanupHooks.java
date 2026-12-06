package com.seagull.biliopt;

import android.app.Activity;
import android.net.Uri;
import android.view.View;
import android.view.ViewParent;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class ContentCleanupHooks {
    private static final Set<String> PROMOTION_TYPES = new java.util.HashSet<>(java.util.Arrays.asList(
            "RESOURCE", "CM", "GAME", "MINI_PROGRAM", "SPECIAL", "COURSE", "AI_RECOMMEND"));

    private ContentCleanupHooks() {}

    static void install(ClassLoader cl, EnumSet<CleanupRule> rules) {
        if (rules.contains(CleanupRule.FEED_AD) || rules.contains(CleanupRule.FEED_LIVE)) {
            try {
                hookFeed(cl, rules.contains(CleanupRule.FEED_AD), rules.contains(CleanupRule.FEED_LIVE));
                HookEntry.log("Registered feed filters");
            } catch (Throwable t) {
                HookEntry.logError("Failed to register feed filters", t);
            }
        }
        for (CleanupRule rule : rules) {
            try {
                switch (rule) {
                    case FEED_AD:
                    case FEED_LIVE: continue;
                    case BANNER_AD: hookBanner(cl); break;
                    case HOME_LIVE_TAB: hookHomeLiveTab(cl); break;
                    case SEARCH_AD: hookSearch(cl); break;
                    case AUTO_REFRESH: hookAutoRefresh(cl); break;
                    case PUBLISH_BUTTON: hookPublishButton(cl); break;
                    case RELATED_PROMOTIONS: hookRelatedPromotions(cl); break;
                    case MINE_SERVICES: hookMineServices(cl); break;
                    case AD_DANMAKU: hookAdDanmaku(cl); break;
                    case COMMENT_AD_LINK: hookCommentAdLinks(cl); break;
                    case OGV_POPUP: hookOgvPopup(cl); break;
                    case OGV_PAY_TIP: hookOgvPayTip(cl); break;
                    case OGV_FOLLOW_LAYER: hookOgvFollowLayer(cl); break;
                    case OPERATION_MODULES: hookOperationModules(cl); break;
                    case CHARGING_EXCLUSIVE: hookChargingExclusive(cl); break;
                }
                HookEntry.log("Registered " + rule.name());
            } catch (Throwable t) {
                HookEntry.logError("Failed to register " + rule.name(), t);
            }
        }
    }

    private static void hookFeed(ClassLoader cl, boolean ads, boolean live) {
        Class<?> adItem = XpCompat.findClass("com.bilibili.pegasus.api.modelv2.AdItem", cl);
        XpCompat.findAndHookMethod("com.bilibili.pegasus.request.PegasusGsonParser", cl,
                "e", "xuz0", new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        Object item = param.getResult();
                        if (item == null) return;
                        if (ads && isFeedAdItem(adItem, item)) {
                            param.setResult(null);
                        } else if (live) {
                            Object cardType = getFieldOptional(item, "cardType");
                            if (cardType == null) cardType = callOptional(item, "getCardType");
                            if ("large_cover_single_v8".equals(cardType)
                                    || "large_cover_v8".equals(cardType) || "small_cover_v9".equals(cardType)) {
                                param.setResult(null);
                            }
                        }
                    }
                });
    }

    private static boolean isFeedAdItem(Class<?> adItem, Object item) {
        if (adItem.isInstance(item)) return true;
        if (Boolean.TRUE.equals(callOptional(item, "isAdCard"))) return true;
        if (Boolean.TRUE.equals(callOptional(item, "isNatualAdCard"))) return true;
        if (getFieldOptional(item, "adInfo") != null) return true;
        if (getFieldOptional(item, "cmInfo") != null) return true;
        if (Boolean.TRUE.equals(getFieldOptional(item, "isAd"))) return true;
        if (Boolean.TRUE.equals(getFieldOptional(item, "isAdLoc"))) return true;
        Object cmMark = getFieldOptional(item, "cmMark");
        if (cmMark instanceof Number && ((Number) cmMark).intValue() != 0) return true;
        return callOptional(item, "getAdInfo") != null;
    }

    private static Object callOptional(Object item, String name) {
        try {
            return XpCompat.callMethod(item, name);
        } catch (NoSuchMethodError ignored) {
            return null;
        }
    }

    private static Object getFieldOptional(Object item, String name) {
        try {
            return XpCompat.getObjectField(item, name);
        } catch (NoSuchFieldError ignored) {
            return null;
        }
    }

    private static void hookBanner(ClassLoader cl) {
        XpCompat.findAndHookMethod("hce", cl, "j", new XpCompat.MethodHook() {
            @Override
            protected void afterHookedMethod(XpCompat.MethodParam param) {
                if (!(param.getResult() instanceof List<?>)) return;
                List<?> original = (List<?>) param.getResult();
                List<Object> filtered = new ArrayList<>(original.size());
                for (Object item : original) {
                    if (item != null) {
                        Object type = XpCompat.callMethod(item, "getType");
                        if ("ad".equals(type) || "ad_compose".equals(type)
                                || "inline_live".equals(type) || "ad_inline_live".equals(type)
                                || XpCompat.callMethod(item, "d") != null) continue;
                    }
                    filtered.add(item);
                }
                if (filtered.size() != original.size()) param.setResult(filtered);
            }
        });
    }

    private static void hookHomeLiveTab(ClassLoader cl) {
        XpCompat.findAndHookMethod("tv.danmaku.bili.home.tab.components.pagebuild.PageBuildComponent",
                cl, "w", List.class, new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        if (!(param.getResult() instanceof List<?>)) return;
                        List<?> original = (List<?>) param.getResult();
                        List<Object> filtered = new ArrayList<>(original.size());
                        for (Object entry : original) {
                            String route = entry == null ? null : (String) XpCompat.getObjectField(entry, "c");
                            if (route == null || !route.startsWith("bilibili://live/home")) {
                                filtered.add(entry);
                            }
                        }
                        // The resolved objects retain their original tab indices.
                        if (filtered.size() != original.size() && !filtered.isEmpty()) {
                            param.setResult(filtered);
                        }
                    }
                });
    }

    private static void hookSearch(ClassLoader cl) {
        Class<?> adItem = XpCompat.findClass("com.bilibili.search2.api.SearchAdItem", cl);
        XpCompat.findAndHookMethod("com.alibaba.fastjson.JSON", cl, "parseObject",
                String.class, Class.class, new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
                        if (param.args[1] == adItem) param.setResult(null);
                    }
                });
    }

    private static void hookAutoRefresh(ClassLoader cl) {
        String vm = "com.bilibili.pegasus.vm.PegasusViewModel";
        XpCompat.findAndHookMethod(vm, cl, "H1", vm, boolean.class,
                "com.bilibili.pegasus.data.request.PegasusFlush", String.class, String.class,
                "ply0", String.class, int.class, int.class, "kotlin.jvm.functions.Function0",
                int.class, new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
                        Object flush = param.args[2];
                        if (!(flush instanceof Enum<?>)) return;
                        String name = ((Enum<?>) flush).name();
                        if (name.startsWith("AUTO_BACK") || "FLUSH_ON_BACK_PRESS".equals(name)) {
                            param.setResult(null);
                        }
                    }
                });
    }

    private static void hookPublishButton(ClassLoader cl) {
        XpCompat.findAndHookMethod("com.bilibili.lib.homepage.widget.HomeTabPublishView", cl,
                "f", int.class, "com.bilibili.lib.homepage.widget.TabHost$h",
                "com.bilibili.lib.homepage.widget.TabHost", new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        View item = (View) param.thisObject;
                        ViewParent parent = item.getParent();
                        while (parent instanceof View && !(parent instanceof LinearLayout)) {
                            item = (View) parent;
                            parent = item.getParent();
                        }
                        if (parent instanceof LinearLayout) item.setVisibility(View.GONE);
                        else ((View) param.thisObject).setVisibility(View.GONE);
                    }
                });
    }

    private static void hookRelatedPromotions(ClassLoader cl) {
        XpCompat.findAndHookMethod(
                "com.bilibili.ship.theseus.united.page.intro.module.relate.DetailRelateService", cl,
                "a", "jh82", new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
                        Object card = param.args[0];
                        if (card == null) return;
                        Object type = XpCompat.getObjectField(card, "a");
                        if (type instanceof Enum<?> && PROMOTION_TYPES.contains(((Enum<?>) type).name())) {
                            param.setResult(null);
                        }
                    }
                });
    }

    private static void hookMineServices(ClassLoader cl) {
        Set<String> titles = new java.util.HashSet<>(java.util.Arrays.asList(
                "游戏中心", "我的游戏", "我的预约", "找游戏", "游戏排行榜",
                "小程序", "我的课程", "免流量服务", "我的钱包", "会员购订单", "我的直播",
                "漫画", "必火推广", "创作中心", "社区中心", "哔哩哔哩公益", "工房", "能量加油站", "充电"));
        String[] routes = {"bilibili://game_center", "bilibili://main/drawer/freedata",
                "bilibili://user_center/lessonsmode", "bilibili://bilipay/mine_wallet",
                "bilibili://mall/mine", "bilibili://mall/order/list", "bilibili://main/drawer/live-center",
                "https://manga.bilibili.com", "bilibili://main/drawer/upper-hot",
                "bilibili://main/drawer/upper-academy"};
        XpCompat.findAndHookMethod("com.bilibili.lib.homepage.mine.MenuGroupV2$Item", cl,
                "getLocalShow", new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        if (!Boolean.TRUE.equals(param.getResult())) return;
                        Object item = param.thisObject;
                        String title = (String) XpCompat.callMethod(item, "getTitle");
                        if (titles.contains(title)) {
                            param.setResult(false);
                            return;
                        }
                        String url = (String) XpCompat.callMethod(item, "getUri");
                        if (url == null) return;
                        String path = Uri.parse(url).buildUpon().clearQuery().fragment(null).build().toString();
                        for (String route : routes) {
                            if (path.equals(route) || path.startsWith(route + "/")) {
                                param.setResult(false);
                                return;
                            }
                        }
                    }
                });
    }

    private static void hookAdDanmaku(ClassLoader cl) {
        XpCompat.findAndHookMethod("com.bilibili.playerbizcommon.biliad.BiliAdDanmakuViewModelv2$Companion",
                cl, "setAdDanmakuInfo", Activity.class, "com.bilibili.playerbizcommon.biliad.AdDanmakuInfo",
                new XpCompat.MethodHook() {
                    @Override
                    protected void beforeHookedMethod(XpCompat.MethodParam param) {
                        param.args[1] = null;
                    }
                });
    }

    private static void hookCommentAdLinks(ClassLoader cl) {
        Class<?> ability = XpCompat.findClass("com.bilibili.ad.adview.comment.AdCommentAbility", cl);
        for (String suffix : new String[]{"Default", "Following", "Story", "StoryImage", "Ugc"}) {
            XpCompat.hookAllMethods(ability, "handleAdCommentClickFor" + suffix,
                    XpCompat.MethodReplacement.returnConstant(false));
        }
    }

    private static void hookOgvPopup(ClassLoader cl) {
        XpCompat.findAndHookMethod("com.bilibili.ship.theseus.ogv.activity.OgvActivityVo",
                cl, "c", new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        if (!param.hasThrowable()) param.setResult(null);
                    }
                });
    }

    private static void hookOgvPayTip(ClassLoader cl) {
        Class<?> combineCls = XpCompat.findClass(
                "com.bilibili.ship.theseus.ogv.intro.paybar.OgvPayBarUIComponentService$create$1$1$2", cl);
        XpCompat.hookAllMethods(combineCls, "invoke", new XpCompat.MethodHook() {
            @Override
            protected void beforeHookedMethod(XpCompat.MethodParam param) {
                if (param.args != null && param.args.length >= 2 && param.args[0] != null
                        && param.args[0].getClass().getName().endsWith(".PayTip")) {
                    param.args[0] = null;
                }
            }
        });
    }

    private static void hookOgvFollowLayer(ClassLoader cl) {
        Class<?> eventCls = XpCompat.findClass("j3p1", cl);
        hookBty0NoOp(cl, eventCls, "iut1");
    }

    private static void hookOperationModules(ClassLoader cl) {
        Class<?> eventCls = XpCompat.findClass("j3p1", cl);
        String[] wrappers = {
                "ptt1", // ACTIVITY_GUIDANCE_BAR (限免票/活动引导横幅)
                "ntt1", // OGV_LIVE_RESERVE (OGV 直播预约条)
                "sut1", // SPONSOR (充电/赞助榜横幅)
                "cnx0", // ACTIVITY (插入活动横幅)
                "q6n1", // MERCHANDISE (详情页带货卡)
                "efw2", // ACTIVITY_IFRAME (活动网页卡)
                "rx70"  // PugvActivityInfo (课程活动卡)
        };
        for (String clsName : wrappers) {
            try {
                hookBty0NoOp(cl, eventCls, clsName);
            } catch (Throwable t) {
                HookEntry.logError("Failed to hook operation wrapper " + clsName, t);
            }
        }
    }

    private static void hookBty0NoOp(ClassLoader cl, Class<?> eventCls, String wrapperClassName) {
        XpCompat.findAndHookMethod(wrapperClassName, cl, "a", eventCls,
                XpCompat.MethodReplacement.DO_NOTHING);
    }

    private static void hookChargingExclusive(ClassLoader cl) {
        XpCompat.findAndHookMethod("com.bilibili.bplus.followingcard.helper.CardDeserializeHelper",
                cl, "a", List.class, new XpCompat.MethodHook() {
                    @Override
                    protected void afterHookedMethod(XpCompat.MethodParam param) {
                        if (!(param.args[0] instanceof List<?>)) return;
                        List<?> list = (List<?>) param.args[0];
                        if (list.isEmpty()) return;
                        List<Object> drop = new ArrayList<>();
                        for (Object card : list) {
                            if (card != null && isUgcPayCard(card)) {
                                drop.add(card);
                            }
                        }
                        if (!drop.isEmpty()) {
                            list.removeAll(drop);
                        }
                    }
                });
    }

    private static boolean isUgcPayCard(Object card) {
        try {
            Object info = XpCompat.getObjectField(card, "cardInfo");
            if (info != null && info.getClass().getName().contains("RepostFollowingCard")) {
                Object origin = XpCompat.getObjectField(info, "originalCard");
                if (origin != null) {
                    return isVideoCardUgcPay(origin);
                }
            }
            return isVideoCardUgcPay(info != null ? info : card);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isVideoCardUgcPay(Object obj) {
        if (obj == null) return false;
        try {
            return Boolean.TRUE.equals(XpCompat.callMethod(obj, "isUgcPay"));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
