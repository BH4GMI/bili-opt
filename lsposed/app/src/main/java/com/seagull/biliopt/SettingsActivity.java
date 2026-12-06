package com.seagull.biliopt;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private final List<Runnable> refreshTasks = new ArrayList<>();
    private boolean refreshingUi;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = OptConfig.getLocalFallbackPrefs(this);

        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        int bgColor = night ? Color.parseColor("#121316") : Color.parseColor("#F5F6F8");
        int cardColor = night ? Color.parseColor("#1E2025") : Color.WHITE;
        int titleColor = night ? Color.parseColor("#F2F4F8") : Color.parseColor("#18191C");
        int subColor = night ? Color.parseColor("#9AA0A6") : Color.parseColor("#61666D");
        int accent = Color.parseColor("#FB7299");
        int dividerColor = night ? Color.parseColor("#2B2E36") : Color.parseColor("#ECEEF2");

        getWindow().setStatusBarColor(bgColor);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bgColor);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        root.setPadding(p, dp(24), p, dp(32));
        scroll.addView(root);

        // Header
        TextView header = new TextView(this);
        header.setText("B站极速优化");
        header.setTextColor(titleColor);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        header.getPaint().setFakeBoldText(true);
        root.addView(header);

        TextView subtitle = new TextView(this);
        subtitle.setText("正在连接 LSPosed 远程配置服务（RemotePreferences）…");
        subtitle.setTextColor(subColor);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);
        statusText = subtitle;

        // Section 1: 启动与业务模块
        addSectionTitle(root, "启动加速与模块精简", accent);
        LinearLayout c1 = createCard(cardColor);
        addToggle(c1, "skip_ad_module", true, "跳过广告模块初始化", "禁止启动期加载 bootAd 商业化组件", titleColor, subColor, dividerColor, true);
        addToggle(c1, "skip_game_center", true, "跳过游戏中心与小游戏预热", "禁用 bootGameCenter、bootSmallApp 及 flash 预热", titleColor, subColor, dividerColor, true);
        addToggle(c1, "skip_live", true, "跳过直播模块初始化", "禁用 bootLive / bootLiveHome / bootLiveStreaming", titleColor, subColor, dividerColor, true);
        addToggle(c1, "skip_pugv", true, "跳过课堂/付费课程模块", "禁用 bootPUGV 模块冷启加载", titleColor, subColor, dividerColor, true);
        addToggle(c1, "lazy_mall", true, "会员购点开再加载", "启动跳过 bootMall，进入会员购页面时按需加载", titleColor, subColor, dividerColor, true);
        addToggle(c1, "disable_webview_preheat", true, "禁用 WebView 内核强更与预热", "避免冷启动拉起 :web 与 Chromium 沙盒进程", titleColor, subColor, dividerColor, false);
        root.addView(c1);

        // Section 2: 功耗与后台服务
        addSectionTitle(root, "功耗优化与后台拦截", accent);
        LinearLayout c2 = createCard(cardColor);
        addToggle(c2, "disable_stack_dumper", true, "禁用后台定时堆栈采集", "屏蔽 StackTraceDumper 定时 dump 与异常上报", titleColor, subColor, dividerColor, true);
        addToggle(c2, "disable_bg_monitor", true, "禁用后台内存监控与拉活", "屏蔽 AppStateTracker 与 RestartJobService", titleColor, subColor, dividerColor, true);
        addToggle(c2, "disable_telemetry", true, "禁用 DAU 与归因上报", "屏蔽 initDauMain、reportSubContract、PerfMetrics", titleColor, subColor, dividerColor, true);
        addToggle(c2, "block_bg_services", true, "拦截无用后台下载/小程序服务", "拦截 ADDownloadService、游戏下载、SmallAppService", titleColor, subColor, dividerColor, false);
        root.addView(c2);

        // Section 3: 竖屏 (Story) 移除
        addSectionTitle(root, "彻底移除竖屏 (Story) 页面", accent);
        LinearLayout c3 = createCard(cardColor);
        addToggle(c3, "hide_story_topleft", true, "移除首页左上角竖屏入口", "将 HomeSideCenterTab.STORY 重写为「我的」", titleColor, subColor, dividerColor, true);
        addToggle(c3, "hide_story_player_btn", true, "隐藏详情页竖屏切换按钮", "屏蔽 StoryEntrance 与 StoryEntranceService 入口", titleColor, subColor, dividerColor, true);
        addToggle(c3, "rewrite_vertical_av", true, "推荐流竖屏卡片转为普通视频", "将 vertical_av 卡片重写为 av 普通详情页", titleColor, subColor, dividerColor, true);
        addToggle(c3, "redirect_story_route", true, "全局路由与 Activity 兜底拦截", "拦截 story 路由并自动重定向至普通视频页", titleColor, subColor, dividerColor, false);
        root.addView(c3);

        // Section 4: 去广告
        addSectionTitle(root, "广告屏蔽 (9.22.0)", accent);
        LinearLayout c4 = createCard(cardColor);
        addToggle(c4, "block_ads", true, "启用全场景商业广告屏蔽", "屏蔽开屏/暂停/带货/结束页/现代商业弹幕/Story/动态/空间/直播广告及评论经营引导", titleColor, subColor, dividerColor, false);
        root.addView(c4);

        // Section 4.5: 主页顶部栏精简
        addSectionTitle(root, "主页顶部栏精简", accent);
        LinearLayout topTabCard = createCard(cardColor);
        addToggle(topTabCard, "hide_top_tab_live", true, "隐藏「直播」标签", "默认删除首页顶部「直播」分栏", titleColor, subColor, dividerColor, true);
        addToggle(topTabCard, "hide_top_tab_hot", false, "隐藏「热门」标签", "隐藏首页顶部「热门」分栏", titleColor, subColor, dividerColor, true);
        addToggle(topTabCard, "hide_top_tab_bangumi", false, "隐藏「动画 / 追番」标签", "隐藏首页顶部「动画 / 追番」分栏", titleColor, subColor, dividerColor, true);
        addToggle(topTabCard, "hide_top_tab_cinema", false, "隐藏「影视」标签", "隐藏首页顶部「影视」分栏", titleColor, subColor, dividerColor, true);
        addToggle(topTabCard, "hide_top_tab_campaign", false, "隐藏「新征程 / 活动」标签", "隐藏非核心运营活动分栏（如「新征程」等）", titleColor, subColor, dividerColor, true);
        addToggle(topTabCard, "hide_top_tab_only_rec", false, "仅保留「推荐」标签", "隐藏除「推荐」外的所有首页顶部分栏", titleColor, subColor, dividerColor, false);
        root.addView(topTabCard);

        addSectionTitle(root, "内容净化", accent);
        LinearLayout cleanupCard = createCard(cardColor);
        CleanupRule[] rules = CleanupRule.values();
        for (CleanupRule rule : rules) {
            addToggle(cleanupCard, rule.key, true, rule.title, rule.description,
                    titleColor, subColor, dividerColor, rule.ordinal() < rules.length - 1);
        }
        root.addView(cleanupCard);

        // Section 5: 更多可选项（默认关闭）
        addSectionTitle(root, "更多可选项（默认关闭，按需开启）", accent);
        LinearLayout c5 = createCard(cardColor);
        addToggle(c5, "skip_bangumi", false, "跳过番剧模块初始化", "不看番剧/国创可开启以进一步提速", titleColor, subColor, dividerColor, true);
        addToggle(c5, "skip_column", false, "跳过专栏模块初始化", "不看图文专栏可开启", titleColor, subColor, dividerColor, true);
        addToggle(c5, "skip_dynamic", false, "跳过动态与关注模块", "仅刷首页推荐、不看动态页可开启", titleColor, subColor, dividerColor, true);
        addToggle(c5, "skip_music", false, "跳过听视频/音频模块", "不使用后台听视频功能可开启", titleColor, subColor, dividerColor, true);
        addToggle(c5, "skip_miui_relay", false, "跳过小米跨设备接力模块", "不使用 HyperOS 跨屏接力可开启", titleColor, subColor, dividerColor, false);
        root.addView(c5);

        // Reset button
        TextView resetBtn = new TextView(this);
        resetBtn.setText("恢复默认推荐配置");
        resetBtn.setTextColor(accent);
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(0, dp(14), 0, dp(14));
        resetBtn.setOnClickListener(v -> {
            prefs.edit().clear().apply();
            Toast.makeText(this, "已恢复默认配置，重新进入页面生效", Toast.LENGTH_SHORT).show();
            recreate();
        });
        root.addView(resetBtn);

        setContentView(scroll);

        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
            @Override
            public void onServiceBind(XposedService service) {
                SharedPreferences remote = service.getRemotePreferences(OptConfig.PREFS_NAME);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    prefs = remote;
                    refreshingUi = true;
                    try {
                        for (Runnable r : refreshTasks) {
                            r.run();
                        }
                    } finally {
                        refreshingUi = false;
                    }
                    if (statusText != null) {
                        statusText.setText("已连接 " + service.getFrameworkName() + " "
                                + service.getFrameworkVersion() + " · RemotePreferences（强杀重开 B 站生效）");
                    }
                });
            }

            @Override
            public void onServiceDied(XposedService service) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (statusText != null) {
                        statusText.setText("LSPosed 远程配置服务已断开，请先在 LSPosed 中启用本模块");
                    }
                });
            }
        });
    }

    private void addSectionTitle(LinearLayout parent, String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.getPaint().setFakeBoldText(true);
        tv.setPadding(dp(4), dp(12), dp(4), dp(8));
        parent.addView(tv);
    }

    private LinearLayout createCard(int bgColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(14));
        card.setBackground(gd);
        card.setPadding(dp(16), dp(4), dp(16), dp(4));
        return card;
    }

    private void addToggle(LinearLayout card, final String key, boolean defVal, String title, String desc,
                           int titleColor, int subColor, int dividerColor, boolean addDivider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(12), 0, dp(12));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(dp(12));
        textCol.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(titleColor);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        textCol.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText(desc);
        tvDesc.setTextColor(subColor);
        tvDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvDesc.setPadding(0, dp(2), 0, 0);
        textCol.addView(tvDesc);

        final Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, defVal));
        refreshTasks.add(() -> sw.setChecked(prefs.getBoolean(key, defVal)));
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (refreshingUi) return;
            prefs.edit().putBoolean(key, isChecked).apply();
            Toast.makeText(this, "已保存，强杀重开 B 站生效", Toast.LENGTH_SHORT).show();
        });

        row.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
        row.addView(textCol);
        row.addView(sw);
        card.addView(row);

        if (addDivider) {
            View div = new View(this);
            div.setBackgroundColor(dividerColor);
            div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1));
            card.addView(div);
        }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
