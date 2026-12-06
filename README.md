# bili-opt (B站极速优化)

面向哔哩哔哩（`tv.danmaku.bili` `9.22.0`）的 LSPosed 优化模块，专注冷启动加速、后台降功耗与拦截竖屏（Story）页面，并接续旧版 B 站净化模块的内容过滤。

## 核心特性
1. **启动加速 (`StartupOptHooks`)**
   - 跳过非必要业务模块初始化：`bootAd`、`bootGameCenter`、`bootLive*`、`bootPUGV`、`bootSmallApp`（保留听视频 `music_module`、番剧、专栏、动态、关注、小米接力）。
   - **会员购点开再加载**：启动阶段延迟 `bootMall`，路由命中 `bilibili://mall` 时按需初始化。
   - 禁用启动期 WebView 内核升级检查、离线规则更新与异步沙盒预热。
   - 禁用小游戏/小程序运行时启动预热。
2. **降功耗与后台拦截 (`PowerOptHooks`)**
   - 禁用 `StackTraceDumper` 后台定时堆栈采集、DAU/渠道归因上报与后台内存监控拉活（`RestartJobService`）。
   - 拦截启动期无用后台服务：`ADDownloadService`、游戏 `DownloadService` / `FileDownloadServiceV2`、`SmallAppService`。
3. **竖屏入口与路由拦截**
   - 首页左上角入口改为「我的」，隐藏详情页竖屏控件，尝试将竖屏推荐的链接转为普通视频链接。
   - 在 BLRouter 新建请求和 Story 拦截器处处理路由。带 AV/BV 标识的 Story 链接改走普通详情页 `united_video`，无有效视频标识的入口被阻止。
4. **内容净化**
   - 恢复首页推荐广告、推荐直播卡、轮播广告、顶部直播标签、搜索广告和返回首页自动刷新过滤。
   - 恢复相关推荐运营卡、番剧自动半屏活动、旧播放器商业弹幕、我的页冗余入口、底部投稿按钮和评论广告蓝链的开关。
   - 更新冷启动开屏广告、暂停广告及倒计时、评论种草、直播品牌与游戏广告卡的 Hook。
   - 设置页「内容净化」中的新增开关默认开启。修改后需结束哔哩哔哩进程并重新打开。

## 构建说明
纯 Java + Xposed API 82，使用 Android Gradle Plugin 9.x（JDK 21）：
```bash
cd lsposed
gradle assembleRelease
```

## 协议
[MIT License](LICENSE)
