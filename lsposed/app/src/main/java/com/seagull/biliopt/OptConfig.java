package com.seagull.biliopt;

import android.content.Context;
import android.content.SharedPreferences;
import io.github.libxposed.api.XposedInterface;

public final class OptConfig {
    public static final String PREFS_NAME = "bili_opt_prefs";
    private static final String PKG = "com.seagull.biliopt";

    // 默认开启的优化项（与当前已移除/优化行为完全一致）
    public boolean skipAdModule = true;
    public boolean skipGameCenter = true;
    public boolean skipLive = true;
    public boolean skipPugv = true;
    public boolean lazyMall = true;
    public boolean disableWebViewPreheat = true;

    public boolean disableStackDumper = true;
    public boolean disableBgMonitor = true;
    public boolean disableTelemetry = true;
    public boolean blockBgServices = true;

    public boolean hideStoryTopLeft = true;
    public boolean hideStoryPlayerBtn = true;
    public boolean rewriteVerticalAv = true;
    public boolean redirectStoryRoute = true;

    public boolean blockAds = true;
    public boolean hideTopTabLive = true;
    public boolean hideTopTabHot = false;
    public boolean hideTopTabBangumi = false;
    public boolean hideTopTabCinema = false;
    public boolean hideTopTabCampaign = false;
    public boolean hideTopTabOnlyRec = false;
    final java.util.EnumSet<CleanupRule> cleanupRules = java.util.EnumSet.allOf(CleanupRule.class);

    // 更多可选项（默认关闭）
    public boolean skipBangumi = false;
    public boolean skipColumn = false;
    public boolean skipDynamic = false;
    public boolean skipMusic = false;
    public boolean skipMiuiRelay = false;

    public boolean hasAnyTopTabHidden() {
        return hideTopTabLive || hideTopTabHot || hideTopTabBangumi
                || hideTopTabCinema || hideTopTabCampaign || hideTopTabOnlyRec;
    }

    public static OptConfig loadForXposed(XposedInterface module) {
        OptConfig cfg = new OptConfig();
        try {
            SharedPreferences prefs = module.getRemotePreferences(PREFS_NAME);
            cfg.readFrom(prefs);
        } catch (Throwable t) {
            HookEntry.logError("RemotePreferences load failed, using defaults", t);
        }
        return cfg;
    }

    public static SharedPreferences getLocalFallbackPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static OptConfig loadFromContext(Context context) {
        OptConfig cfg = new OptConfig();
        cfg.readFrom(getLocalFallbackPrefs(context));
        return cfg;
    }

    private void readFrom(SharedPreferences p) {
        if (p == null) return;
        skipAdModule = p.getBoolean("skip_ad_module", true);
        skipGameCenter = p.getBoolean("skip_game_center", true);
        skipLive = p.getBoolean("skip_live", true);
        skipPugv = p.getBoolean("skip_pugv", true);
        lazyMall = p.getBoolean("lazy_mall", true);
        disableWebViewPreheat = p.getBoolean("disable_webview_preheat", true);

        disableStackDumper = p.getBoolean("disable_stack_dumper", true);
        disableBgMonitor = p.getBoolean("disable_bg_monitor", true);
        disableTelemetry = p.getBoolean("disable_telemetry", true);
        blockBgServices = p.getBoolean("block_bg_services", true);

        hideStoryTopLeft = p.getBoolean("hide_story_topleft", true);
        hideStoryPlayerBtn = p.getBoolean("hide_story_player_btn", true);
        rewriteVerticalAv = p.getBoolean("rewrite_vertical_av", true);
        redirectStoryRoute = p.getBoolean("redirect_story_route", true);

        blockAds = p.getBoolean("block_ads", true);
        hideTopTabLive = p.getBoolean("hide_top_tab_live", true);
        hideTopTabHot = p.getBoolean("hide_top_tab_hot", false);
        hideTopTabBangumi = p.getBoolean("hide_top_tab_bangumi", false);
        hideTopTabCinema = p.getBoolean("hide_top_tab_cinema", false);
        hideTopTabCampaign = p.getBoolean("hide_top_tab_campaign", false);
        hideTopTabOnlyRec = p.getBoolean("hide_top_tab_only_rec", false);
        for (CleanupRule rule : CleanupRule.values()) {
            if (!rule.enabled(p)) cleanupRules.remove(rule);
        }

        skipBangumi = p.getBoolean("skip_bangumi", false);
        skipColumn = p.getBoolean("skip_column", false);
        skipDynamic = p.getBoolean("skip_dynamic", false);
        skipMusic = p.getBoolean("skip_music", false);
        skipMiuiRelay = p.getBoolean("skip_miui_relay", false);
    }
}
