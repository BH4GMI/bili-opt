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

## 2026-12-06 · 旧版净化迁移至 1.1

- [x] 定位旧模块 `bilibili-adfree/lsposed`，以 `MainHook.java` 和 `Config.java` 为迁移基线。
- [x] 核对宿主 9.22.0 (9220300) APK。原始样本放在忽略跟踪的 `target/`，SHA-256 为 `A42639BC248745957166FE1F4D2345F64C2D3E10F9073204046A6F960083CD22`。
- [x] 迁移已确认的首页、搜索、我的页、投稿、播放页、评论和开屏规则，更新设置页。
- [x] 将 Story 路由修正为 `getTargetUri()`、`newBuilder()`、`setTargetUri()`、`united_video`，并在新版 `t3o2.intercept` 提供二次拦截。播放器 Compose 入口按 DEX 中的 Story 专用渲染方法挂钩。
- [x] 调试版实机启动并记录 Hook 注册。外部 `bilibili://story/170001` 获得 `Story route story redirected`，打开 `UnitedBizDetailsActivity`。半透明和快捷入口不通过相同的外部 Intent 过滤器，仍待从宿主内部验证。
- [ ] 剩余待定位或验证的旧功能包含动态商业卡、老内容回填、充电专属卡、现代播放器商业弹幕、空间店铺、播放结束页广告、经营组件提示和部分直播/详情页运营模块。已注册的过滤项仍需实际素材命中验证。

- [x] 1.1 调试版复测 `bilibili://story/BV17x411w7KC`，日志确认重定向，落到 `UnitedBizDetailsActivity`。旧播放器商业弹幕 Hook 注册成功。
- [x] 正式签名发行版覆盖安装后，再测 `bilibili://story/170001`，任务栈显示普通详情页已恢复到前台。结束测试播放并返回首页。
- 发行版 `output/bili-opt-1.1-release-signed.apk`，SHA-256 `CE1060AD96E6FB40F0F9670E4DEBEA5B161C3E91484C63A7E9EB7F66BF95F2F2`。

## 2026-12-06 播放器下方广告取证

- [x] 通过 ADB 截取原现场和 UI 树，记录前台 Activity 与宿主日志。证据位于 `output/ad-capture-20261206-213155/`，包含 `screen.png`、`ad-node.xml`、`ui.xml`、`activity.txt`、`logcat-filtered.txt`。
- [x] 普通详情页 `UnitedBizDetailsActivity` 的竖比例视频下方、简介和评论栏上方出现 VITURE Pro 2 广告。UI 节点为 `ad_content_layout`、`ad_tag_with_dot`，日志给出渲染类 `com.bilibili.ad.adview.videodetail.upper.common.expr.view.AdTagWithDotLayout`。
- [x] 旧模块 `hookVideoUpperAd` 专门拦截 `IAdUnderPlayer` 的 `getUpperAdView`、`getUpperHDView`、`getUpperNestView`。当前 1.1 的详情页广告规则缺少这组实现，与这次漏出的广告位吻合。本轮只取证与比对源码，未点击广告、重启应用或修改模块。

## 2026-12-06 播放器下方广告修复（1.1.1）

- [x] 在 9.22.0 DEX 中确认 `wcw0$e` 实现 `IAdUnderPlayer`。旧、新详情页广告消费者都调用该接口，并处理空回调。沿用旧模块的做法，三个广告专用方法在创建广告视图前返回空。
- [x] Gradle 9.4.1、JDK 21 离线构建 Debug 和 Release。Release 用本机签名脚本签名并校验，SHA-256 为 `5E64D5B85F94013A11CF4D016822508B7E519F57E375E33DDB462D33F58C2D36`。ADB 覆盖安装后确认版本 1.1.1 / 3。
- [x] 原视频 `av117734700488855` 从普通视频链接打开，以及从 Story 链接跳到 `UnitedBizDetailsActivity` 后，UI 树都找到同一视频标题和简介，广告容器、广告标签与 VITURE 标题均消失。简介栏上移 228 像素。截屏和 XML 保存在上述取证目录。冷启动 Story 测试确认进入普通详情页，但该次 UI dump 选到了副屏，广告位检查采用正常启动后的主屏样本。
- 本轮验证覆盖现场抓到的详情页广告位。HD 和嵌套分支已按同一接口拦截，未取得独立广告素材验证。

## 2026-12-06 剩余旧版规则移植（1.2.0 / versionCode 4）

- [x] 通过 `androguard` 在 9.22.0 DEX 中定位其余未移植规则的混淆映射：
  - 商业广告网关与实现：`wcw0$a` (`IAdMerchandise`)、`rcw0` (`GAdPegasus.needInterceptor`)、`ucw0` (`GAdStory.createSection` / `getStoryNatureCart`)、`ncw0` (`GAdFollowing.createAdSourceContentWrapper`)、`tcw0$a` (`IAdShop`)、`ocw0` (`GAdLive`)。
  - 现代商业弹幕：`com.bilibili.ad.adview.videodetail.danmakuv2.a` 方法从 `c`/`e` 变为 `d(ReportCommonParams, a$a)` 与 `f(DmAdvert)`。
  - 播放结束页 CM：`UGCEndPageCMRelatedComponentsTransformer.b(RelateCard, boolean)`（旧版为 `a`）。
  - 直播间运营容器路径修复：`com.bilibili.bililive.room.ui.roomv3.operating4.ui.LiveRoomOperationContainer`（原写了不存在的 `ui.operation` 包），并补上 `LiveGoldBoxView.onViewBind`、`LiveRoomShoppingBubbleTextView.c`、`AdLiveCardApiManager`。
  - 详情页运营与番剧组件：`bty0.a(j3p1)` 体系定位 `iut1` (追番引导层) 及 `ptt1`、`ntt1`、`sut1`、`cnx0`、`q6n1`、`efw2`、`rx70`；`OgvPayBarUIComponentService$create$1$1$2.invoke`、`VideoDetailPanelHelper.show`、`AdCommentComponentManager`、`CardDeserializeHelper.a`（充电专属卡过滤）。
- [x] 新增 `CleanupRule`：`OGV_PAY_TIP`、`OGV_FOLLOW_LAYER`、`OPERATION_MODULES`、`CHARGING_EXCLUSIVE`，同步更新 `SettingsActivity`、`AdBlockHooks`、`ContentCleanupHooks`，升至 `1.2.0` / `versionCode 4`。
- [x] Gradle 9.4.1 + JDK 21 离线编译 Release/Debug，签名并安装 `cases/bili-opt/output/bili-opt-1.2.0-release-signed.apk`（SHA-256: `ED97F116570A6FAB8E2FBE531C66AC4E9DECA97B9282790CD0EF732CDCA8FBD7`）。
- [x] 实机冷启 `tv.danmaku.bili` 并打开 `av117734700488855`，进入 `UnitedBizDetailsActivity` 正常，`LSPosedFramework` 无 `BiliOpt` 错误日志。

## 2026-12-06 迁移至 Modern Xposed API（libxposed 101 / 1.3.0 / versionCode 5）

- [x] 定位 LSPosed v2.2.1 (7912) 提示「此模块使用了已废弃且即将移除的功能」原因：`daemon.apk` (`Lu8.t`) 扫描 `/data/misc/apexdata/<uuid>/prefs/<pkg>/*.xml` 中带 `OTHERS_READ` 权限的文件（即 Legacy `xposedsharedprefs` / `MODE_WORLD_READABLE`）。
- [x] 迁移至 `io.github.libxposed:api:101.0.1` + `io.github.libxposed:service:101.0.0`：
  - `minSdk` 升至 `26`，移除 `de.robv.android.xposed:api:82`、`assets/xposed_init` 与 `AndroidManifest.xml` 中全部 Legacy `xposed*` `<meta-data>`；新增 `META-INF/xposed/{module.prop,java_init.list,scope.list}`（`minApiVersion=101`, `targetApiVersion=101`）。
  - 新增 `XpCompat.java` 纯反射/Hook 兼容层，基于 `XposedModule` (`HookEntry`) 的 `hook(Executable).intercept(...)` 驱动全部既有 Hook；`OptConfig` 与 `SettingsActivity` 改用 `XposedInterface.getRemotePreferences` 与 `XposedServiceHelper.registerListener` + `XposedService.getRemotePreferences`。
- [x] 清理设备残留旧 `bili_opt_prefs.xml`，签名安装 `cases/bili-opt/output/bili-opt-1.3.0-release-signed.apk`（SHA-256: `C765F0D7DCCDA8580AC30ECFAC5A5D1AD09C11E7D0C8AEF1A90326990B8D723A`），并通过诊断版实机验证 `tv.danmaku.bili` 与 `:download` 进程全部 16 条规则加载成功、无报错（随后切回 Release 签名版）。

## 2026-12-07 首页「创作推广」广告修复（1.3.1 / versionCode 6）

- [x] 实机抓屏取证 `cases/bili-opt/output/home-ad-20261207-031034/home_ad.png`；同时定位 9.22.0 DEX 与 `XpCompat` 两处根因：
  1. `XpCompat.findMethodExact` / `findBestMethod` / `findField` 原抛出 `RuntimeException` 而非 `NoSuchMethodError` / `NoSuchFieldError`，导致 `ContentCleanupHooks.callOptional` 捕获失败并在 `PegasusGsonParser.e(xuz0)` 回调中抛出异常，使首页 Feed 过滤失效。
  2. 9.22.0 `BasicIndexItem` 没有 `getAdInfo()` 方法（字段为 `adInfo`），且「创作推广」属于自然流商业卡片，对应 `isNatualAdCard()`（`FeedAdInfoKt.isNatureAd(adInfo)`）、`adInfo`、`cmInfo`、`isAd`、`isAdLoc`、`cmMark` 等字段。
- [x] 修复 `XpCompat.java` 抛出精确的 `NoSuchMethodError` / `NoSuchFieldError`；在 `ContentCleanupHooks.hookFeed` 新增 `isFeedAdItem` 与 `getFieldOptional`，覆盖 `AdItem`、`isAdCard()`、`isNatualAdCard()`、`adInfo`、`cmInfo`、`isAd`、`isAdLoc`、`cmMark != 0` 与 `getAdInfo()`。
- [x] 升至 `1.3.1` / `versionCode 6`，离线编译并签名安装 `cases/bili-opt/output/bili-opt-1.3.1-release-signed.apk`（SHA-256: `451939AE1C7FA8434638091E865BA95DAD2B28D0AFE5D13BEA01A8540834DCF6`），冷启动 `tv.danmaku.bili` 实机截屏 `home_after_131.png` 确认首页流无推广/广告卡片。

## 2026-12-07 主页顶部栏 GUI 可选删除（1.3.2 / versionCode 7）

- [x] `uiautomator` 实机定位 `9.22.0` 主页顶部栏实际为 View 体系 `tv.danmaku.bili:id/tabs_shader_container`（`HomeFragmentV2`），而非 `khome` Compose (`HomeTopTabKt`) 或 `PageBuildComponent`。
- [x] 在 `OptConfig` 与 `SettingsActivity` 新增「主页顶部栏精简」独立分组，提供 6 项开关：`隐藏「直播」标签`（默认开启）、`隐藏「热门」标签`、`隐藏「动画 / 追番」标签`、`隐藏「影视」标签`、`隐藏「新征程 / 活动」标签`、`仅保留「推荐」标签`（移除 `CleanupRule.HOME_LIVE_TAB` 避免重复开关）。
- [x] 拦截 `HomeFragmentV2.Qf()` 返回的 `BasePrimaryMultiPageFragment$b` 列表按标题/路由过滤，并在 `HomeFragmentV2.onViewCreated` 修正默认选中索引落回「推荐」（避免删掉首位「直播」后默认停在「热门」）；同时保留 `h1r0` / `ptq0` / `HomeTopTabKt.b` / `PageBuildComponent.w` 兼容路径。
- [x] 升至 `1.3.2` / `versionCode 7`，签名安装 `cases/bili-opt/output/bili-opt-1.3.2-release-signed.apk`（SHA-256: `BA35CD68ABE5B653F09227BB813B47C01172CADFC42B12982D8B707CB64AE0DD`），实机冷启动截屏 `home_after_rec.png` 验证顶部栏已移除「直播」且默认选中「推荐」。
