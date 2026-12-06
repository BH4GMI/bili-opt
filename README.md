# bili-opt (B站极速优化)

面向哔哩哔哩（`tv.danmaku.bili` `9.22.0`）的 LSPosed 优化模块，专注冷启动加速、后台降功耗与完全移除类抖音竖屏（Story）页面。

## 核心特性
1. **启动加速 (`StartupOptHooks`)**
   - 跳过非必要业务模块初始化：`bootAd`、`bootGameCenter`、`bootLive*`、`bootPUGV`、`bootSmallApp`（保留听视频 `music_module`、番剧、专栏、动态、关注、小米接力）。
   - **会员购点开再加载**：启动阶段延迟 `bootMall`，路由命中 `bilibili://mall` 时按需初始化。
   - 禁用启动期 WebView 内核升级检查、离线规则更新与异步沙盒预热。
   - 禁用小游戏/小程序运行时启动预热。
2. **降功耗与后台拦截 (`PowerOptHooks`)**
   - 禁用 `StackTraceDumper` 后台定时堆栈采集、DAU/渠道归因上报与后台内存监控拉活（`RestartJobService`）。
   - 拦截启动期无用后台服务：`ADDownloadService`、游戏 `DownloadService` / `FileDownloadServiceV2`、`SmallAppService`。
3. **完全移除竖屏（Story）页面 (`StoryRemovalHooks`)**
   - 首页左上角 `HomeSideCenterTab.STORY` 重写为 `MINE`。
   - 视频详情页隐藏竖屏入口按钮（`StoryEntrance` / `StoryEntranceService`）。
   - 推荐流 `vertical_av` 卡片重写为普通 `av`。
   - 全局路由（`BLRouter.newCall`）与 `StoryVideoActivity` / `StoryTransparentActivity` 兜底拦截：带 `aid` 重定向至普通详情页 `bilibili://video/{aid}`，无 `aid` 直接关闭。
4. **去广告 (`AdBlockHooks`)**
   - 适配 `9.22.0` 详情页暂停广告、相关推荐广告、直播间运营/广告卡片与种草浮层。

## 构建说明
纯 Java + Xposed API 82，使用 Android Gradle Plugin 9.x（JDK 21）：
```bash
cd lsposed
gradle assembleRelease
```

## 协议
[MIT License](LICENSE)
