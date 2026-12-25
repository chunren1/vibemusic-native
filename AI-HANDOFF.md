# AI-HANDOFF — vibemusic-native（Android 客户端）

> 给"换模型/换 agent"用的交接书。**只写会过期的东西（现状、在飞、雷区）**；
> 稳定知识在 `AGENTS.md`（工具链冻结、分层、命令、禁止项），不要在这里重复。
> 最后核对：2026-12-25。

## 0. 30 秒进入状态

1. 读 `AGENTS.md`（比本文件更重要：工具链、分层、交付三验、禁止项）；
2. 读本文件第 2、3 节（现状与雷区）；
3. 动 UI 前看 `UiTheme.kt` 与 `UiAtoms.kt`，**颜色只从语义 token 取**。

## 1. 结构（单 Activity / 单模块）

```
app/src/main/java/com/cyk666/vibemusic/
├── MainActivity.kt      页面编排与状态宿主（4 个底部 tab + 二级页/浮层，枚举见 Screen.kt）
├── PlaybackService.kt   唯一 ExoPlayer 持有者（别在别处 new）
├── VibeApi.kt           后端契约（改接口先看这里）
├── UiTheme.kt           四套主题（三深一浅）+ 表面层级/语义色 token
└── *Screen.kt / *Store.kt / *Ui.kt
```

## 2. 现状（2026-12-25）

- 版本：**3.2.19-ai（versionCode 155）**，已发布；更准确的版本以 `git tag --sort=-creatordate | head -1` 为准；
- 测试：**1315 用例 0 失败**，`./gradlew testDebugUnitTest --offline` 实测 **约 1 分 46 秒**（maxParallelForks=4 并行分片，已开构建缓存与 configuration-cache）；
- 主题：**四套主题**（曜石暖金 / 纯黑冷银 / 暖灰铜橙 / 宣纸浅金），颜色走语义 token，`scripts/check-colors.sh` 在 CI 拦截裸色值；浅色主题会自动切换系统栏图标与遮罩；
- 更新器：`UpdateCheck.kt` 直接请求 **GitHub 公开 release API** 与 Gitee 镜像 → **本仓必须保持公开**，转私有会让应用内更新全挂。

### 最近的改动（容易被改回去）

| 改动 | 为什么 |
|---|---|
| 颜色收敛为语义 token + `check-colors.sh` | 之前 5 份私有色板、29 处裸色值，加主题时一半界面不跟着变 |
| 播放链路新增"重试前清缓存" | 缓存按 URL 存，文件换了会读到旧片段（"拖到中间整首废"） |
| 后端流地址新增 `X-File-Version` 响应头 | 预留给客户端做缓存键，**尚未接入 URL**，别以为是死代码 |
| 返回键收敛到 `mainBackTarget()`（Screen.kt 纯函数） | 播放页曾被当成 tab，返回直接 finish；歌单详情写死回管理页，从「我的」进去会落错地方 |
| 「偶遇心动单曲」启动加载：**缓存 seed 也算落地** | 缓存新鲜时 SWR 不发请求，若只算网络返回则启动加载永不触发；判断门 = `shouldLoadEncounter()`（纯函数 + 单测） |
| 播放页背景全出血 + `clipToBounds` | 底部会露出封面模糊色带（系统栏透明） |
| 图标恢复为**旧版橙色频谱**（5 根柱子），不再用音符造型 | 用户嫌新画的音符"太丑"，要求"用以前那个、改成橙色就行"；前景层按 adaptive 圆形安全区缩到 50% |
| 通知栏对齐网易云：副标题 `歌手 - 专辑` + 自定义按钮 ♡收藏 / 词歌词 | `VibeNotificationProvider` 覆写副标题；`MediaSession.setCustomLayout` + `onCustomCommand`；`FavState` 进程内共享；歌词走 `EXTRA_OPEN_LYRICS` 拉起 |
| 新增「相似歌曲」弹层（播放页操作条 → EXPLORE 图标） | A1：调后端 `/api/recommend/similar`（同歌手优先 + 歌名补位）；路径拼装用 `URLEncoder` 便于 JVM 单测 |
| 播放中被语音助手抢焦点：允许**短阶梯**补试（3/6/12/24s） | 千问等用永久焦点做 TTS，Media3 不回发 GAIN，此前策略 `playedBefore → -1` 导致"按两下才响" |
| 通知栏按钮排布：**♡ / 上一首 / 播放 / 下一首 / 词** | 覆写 `getMediaButtons` 重排；收藏点击失败/未登录加 Toast + `notif-fav-*` 诊断，避免静默无反馈 |
| Gitee 镜像：APK 上传单次 25 分钟 + 低速检测（180s 低于 2KB/s 才放弃）+ 最多 3 次 + 幂等查资产；查 release 一律按 tag 直查 `/releases/tags/{tag}`；匿名自证最多 5 次重试 | GitHub 美国构建机→Gitee 上传常只有 12~17 KB/s；超时可能只是响应丢了，重试前查资产防重。2026-12-25 v3.2.17 实测：`/releases` 列表接口排序/分页不可靠（前 20 条全是老 beta 版），且自证 curl 无重试时一次 SSL 超时就被误判 MISSING_RELEASE（其实 release 与 APK 都已 201 落地）；Gitee 422 PATCH body 还必须带 `tag_name` 和 `name` 否则 400 |
| 2026-12-25 审查优化（随 **3.2.17-ai / 153** 发布） | 会话准入安全门 + 网络取消统一 + JSON 解析移出主线程 + 诊断/缓存/CI/清理，当次全量 1298 单测绿（当前 1315） |
| `PlaybackService` 控制器准入：仅 `isTrusted` / 本包名 / `SystemUI` 放行，其余 `reject()`（`SessionAccessPolicy.kt`） | 服务 `exported=true`，不拦则任意 App 可连会话改收藏；外部不可信拒绝逻辑勿删（车机/第三方语音助手真机表现待验） |
| `VibeApi` 网络统一走 `HttpAwait.awaitBody`（`suspendCancellableCoroutine`），已去掉 Retrofit 与 `media3.ui` 依赖 | 协程取消即 `call.cancel()`；旧 `suspendCoroutine` 取消刷新不释放 `refreshMutex` 曾卡死续期；勿再引回 Retrofit |
| 公共数据接口「取数 + JSON 解析」整体包 `offMain`（`Dispatchers.Default`），`PublicApiOffMainWiringTest` 守此纪律 | `awaitBody` 恢复回协程上下文：只把 HTTP 放后台、解析留外面，解析仍会在 Main 跑 |
| 冷启动种子走 `readHotspotDecoded`：Default 解码、回 Main 写状态，缓存命中即使解码为 null 也返回 Pair | `dailySettled`/`guessSettled` 必须在缓存命中时置位，否则「偶遇」启动加载又不会触发 |
| `SilentFail` 限流非致命上报（Bugly `postCatchedException`，守护线程）+ `PlayDiag` 内存镜像 + `play-diag-io` 单线程 `commit` 落盘（`RING_MAX=32`） | 旧 `PlayDiag` 每次主线程拼 ring JSON + `apply`，`QueuedWork` 会反卡主线程；`commit` 只能在写盘线程跑 |
| `playerOrigin`/`playlistOrigin` 用 `rememberSaveable(stateSaver = ScreenSaver)`；`app/compose-stability.conf` 声明 `List` stable；队列行用 `rememberStableCallback` | 已核验全仓 Compose 状态 List 无原地修改（都是新建列表替换）；若未来引入原地改 List 必须先撤 `kotlin.collections.List` 声明 |
| `wantsRelease` 只匹配打包/签名任务；smoke 单次跑 `testDebugUnitTest assembleDebug lintRelease`；release 无条件跑 4 个 shell 守卫并合并 `lintRelease assembleRelease` | 旧写法按名字含 `Release` 拦 `lintRelease`，无密钥环境跑不了 lint；签名密码只在打 release 包时才强制 |
| 搜索点歌默认**用当前搜索结果列表替换播放队列**（同网易云/QQ/Spotify）；设置“播放 → 点歌仅插播单曲”可切回旧行为（`SearchPrefs.kt` 持久化）；各歌曲菜单新增“下一首播放”（`insertPlayNext`，插到当前曲后、允许重复、不切歌） | 旧行为每次搜索点歌都往现有队列插一条且不查重，反复点同一首会堆出相同条目；手动“下一首播放/加入歌单”保留允许重复。`playSingleFromSearch` 经 `placeSearchTap` 分流，`SearchQueuePlacementTest` 守两套放置规则 |
| 2026-12-25 前端视觉升级：动效基建 `AppMotion.kt`（时长/弹簧/按压/入场/触觉）+ 自绘胶囊底栏 + 播放页环境光/黑胶纹路/转场/控件微交互 + 第四套浅色主题「宣纸·金」+ Web 全局 token/玻璃/卡片入场/移动端播放页 | 视觉与交互向主流大厂看齐；新 UI 必须沿用 `Radius`/`Space`/`AppType`/主题 token（4 个守卫照旧）；修改既有超基线文件时只能做“行内替换”，要加新逻辑就抽新文件（新文件 <400 纯 LOC）；浅色主题由 `AppThemeTest` 对比度断言守着 |

## 3. 雷区

- ❌ **不要改冻结工具链**（Kotlin / AGP / Gradle / minSdk），需用户批准；
- ❌ **不要引入新依赖**（未经同意），JSON 固定走 `org.json`；
- ❌ **不要用拦截 session 回调处理带声媒体键**（已两次回滚，见 README）；
- ❌ **不要碰 `com.cyk666.vibemusic.dev`**（用户自写的另一版本，另立项目）；
- ❌ 不要提交 keystore / `local.properties` / `build/` / `*.apk`；
- ⚠️ 单测全绿 ≠ 能用：改播放/导航后必须真机验证（历史上 P0 就是这样漏的）；
- ⚠️ 新增文件纯 LOC 上限 400，超了先想"是不是塞了两个概念"。

## 4. 命令（含耗时）

冷启动打点（B3）：`adb logcat -s VibeStartup` 输出一行
`appCreate=… activityCreate=… contentSet=… firstFrame=… daily=… guess=… hot=… encounter=… total=…`，
同时进 PlayDiag 环形缓冲（短码 `startup a100,d900,…`）。打点入口在 `StartupTrace.kt`。

```bash
./gradlew testDebugUnitTest --no-daemon   # CI 同款验收门，必须全绿（本地复用 daemon + 缓存实测约 1m46s）
./gradlew lintRelease                     # lint 门禁：wantsRelease 已收窄，无 keystore 密码也能跑
./gradlew assembleDebug --no-daemon       # 约 2 分钟
./gradlew --stop                          # 小内存机器用完杀 daemon
git tag vX.Y.Z-ai && git push origin vX.Y.Z-ai   # 触发发版 CI
```

发版前三验：单测全绿 + 构建成功 + `aapt`/`apksigner` 校验通过。

## 5. 多 agent 协作

- **单文件属主**：`PlaybackService.kt`、`MainActivity.kt`、`VibeApi.kt` 同一时刻只让一个 agent 改；
- `AGENTS.md` 与本文**只由人改**，agent 只读（AGENTS.md 里写了理由）；
- 提交前缀沿用仓库惯例（`feat(app)` / `fix(app)` / `perf` / `refactor` / `chore(release)`；tag 更新说明只抓 `feat|fix|perf|refactor`）；
- 并行时按页面分工（首页/播放/歌单/设置），不要两人同时动 `UiTheme.kt`；
- 交接时把策略变化写回第 2 节。

## 6. 第一小时清单

- [ ] `git log --oneline -10`
- [ ] 跑一次 `testDebugUnitTest`，确认 1315 例全绿
- [ ] 真机装当前发布版本，切四套主题（含宣纸浅色）看颜色/系统栏图标是否跟着变
- [ ] 读第 2 节，确认不把最近改动改回去
