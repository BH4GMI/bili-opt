package com.seagull.biliopt;

import android.content.SharedPreferences;

enum CleanupRule {
    FEED_AD("首页推荐广告", "过滤推荐流的广告卡，保留普通视频"),
    FEED_LIVE("首页直播推荐卡", "从首页推荐流过滤直播卡片"),
    BANNER_AD("首页轮播广告", "过滤轮播中的广告和内嵌直播"),
    HOME_LIVE_TAB("首页直播标签", "隐藏首页顶部直播入口"),
    SEARCH_AD("搜索广告", "过滤搜索结果中的商业广告卡"),
    AUTO_REFRESH("首页自动刷新", "阻止返回键和切回前台触发的刷新"),
    PUBLISH_BUTTON("底栏投稿按钮", "隐藏底部导航栏的投稿入口"),
    RELATED_PROMOTIONS("相关推荐运营卡", "过滤收藏集、商业推广及活动卡片"),
    MINE_SERVICES("我的页冗余服务", "隐藏游戏、钱包、漫画、直播中心等入口"),
    AD_DANMAKU("旧播放器商业弹幕", "清空旧播放器的商业弹幕数据"),
    COMMENT_AD_LINK("评论广告蓝链", "屏蔽商业广告点击处理"),
    OGV_POPUP("番剧自动半屏活动", "屏蔽自动弹出的活动网页"),
    OGV_PAY_TIP("番剧活动提示条", "屏蔽播放页付费条及专享活动胶囊"),
    OGV_FOLLOW_LAYER("播放器追番浮层", "屏蔽播放中弹出的追番/关注引导小窗"),
    OPERATION_MODULES("详情页运营横幅", "屏蔽限免票、赞助榜、带货卡、网页活动及预约条"),
    CHARGING_EXCLUSIVE("动态充电专属卡", "过滤动态流中的充电专属付费视频卡");

    final String key;
    final String title;
    final String description;

    CleanupRule(String title, String description) {
        this.key = "cleanup_" + name().toLowerCase(java.util.Locale.ROOT);
        this.title = title;
        this.description = description;
    }

    boolean enabled(SharedPreferences prefs) {
        return prefs.getBoolean(key, true);
    }
}
