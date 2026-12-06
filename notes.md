# bili-opt 案例笔记

## 目标
- 包名: `tv.danmaku.bili`
- 版本: `9.22.0` (`versionCode=9220300`, `targetSdk=35`)
- 样本: `target/base.apk`
- 大小: `254,982,524` bytes (~243 MB)
- SHA-256: `A42639BC248745957166FE1F4D2345F64C2D3E10F9073204046A6F960083CD22`
- 模块包名: `com.seagull.biliopt` (`B站极速优化`)
- 最终发行版产物: `output/bili-opt-1.0-release.apk`
- 发行版 SHA-256: `F6467B908D30E240F36ED6D2BB89DC1DF7D5F6AF2FC7C4FAF93FFF0E46A144D9`

## 已实现优化
1. **启动加速 (`StartupOptHooks`)**
   - 跳过 Gripper 非必要业务模块：`bootAd`、`bootGameCenter`、`bootLive`、`bootLiveHome`、`bootLiveStreaming`、`bootPUGV`、`bootSmallApp`（保留 `music_module` 听视频、`bili_miui_relay_module`、`bangumi_module`、`column_module`、`dynamic_view*_module`、`following_module`）。
   - **会员购点开再加载**：启动阶段跳过 `bootMall` 并保存 `GBiliContext`，路由命中 `bilibili://mall` / `mall.bilibili.com` 时按需初始化。
   - 禁用 WebView 内核升级检查与异步预热（`EntryPointKt.getWebViewKernelUpgrade*` / `getWebViewUiForceWait*`、`InitWebViewKernelUpgradeKt`、`WebViewStartUpOptKt`、`InitWebviewOfflineKt`、`PreGetCookieManagerKt`）。
   - 禁用小游戏/小程序运行时预热（`PreheatMiniRuntimeXKt`、`RestoreMiniGameWidgetOnStartupKt`）。
2. **降功耗与后台服务拦截 (`PowerOptHooks`)**
   - 禁用 `StackTraceDumper` 后台定时堆栈采集与异常上报（对 `int`/`void`/`boolean` 返回值做安全适配）。
   - 禁用 `AppStateTracker` 后台内存监控与 `RestartJobService` 拉活；禁用 `initDauMain`、`reportSubContract`、`PerfMetrics`。
   - 通过 `ContextWrapper.startService` / `startForegroundService` / `bindService` 拦截 `ADDownloadService`、`com.bilibili.game.service.DownloadService`、`FileDownloadServiceV2`、`SmallAppService`、`RestartJobService`。
3. **完全删除类似抖音的竖屏页面 (`StoryRemovalHooks`)**
   - 首页左上角 `HomeSideCenterTab.STORY` 重写为 `HomeSideCenterTab.MINE`。
   - 视频详情页隐藏竖屏按钮（`StoryEntrance.getPlayStory`/`getArcPlayStory` -> `false`，`StoryEntranceService$verticalStoryVisibleBaseFlow$1` -> `false`）。
   - 首页推荐流 `BasicIndexItem` 中 `vertical_av` 重写为普通 `av` 及 `bilibili://video/{aid}`。
   - `BLRouter.newCall` 与 `StoryVideoActivity`/`StoryTransparentActivity.onCreate` 兜底拦截：带 `aid` 重定向至 `bilibili://video/{aid}`（普通详情页），无 `aid` 直接阻止/关闭。
4. **9.22.0 去广告 (`AdBlockHooks`)**
   - 覆盖 `VDPausedPage.requestPausedPage`、`VideoRelateAdViewFactory`、`AdLiveCardServiceImpl`、`GameLiveCardServiceImpl`、`LiveRoomOperationContainer`、`PlantSeedsSection`、`AdCommentAbility`，并已卸载报错旧模块 `com.seagull.biliadfree`。

## 实机验证结果（测试机）
- **冷启动耗时**：基线 `864 ms` -> 优化后调试版 `480 ms`、发行版 `499 ms`（提速 **~42%~44%**）。
- **后台进程**：冷启动后不再拉起 `tv.danmaku.bili:web` 及 2 个 `com.google.android.webview:sandboxed_process0` 进程；`ADDownloadService`、`DownloadService`、`SmallAppService` 均被成功拦截。
- **Story 竖屏拦截**：测试 `am start -W -a android.intent.action.VIEW -d "bilibili://story/170001" tv.danmaku.bili`，日志确认重定向并最终聚焦 `UnitedBizDetailsActivity`。
- **会员购懒加载**：测试 `bilibili://mall/home`，正常打开 `MallFragmentLoaderActivity`，无崩溃。
