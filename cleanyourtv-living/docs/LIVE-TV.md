# 内置直播分页

`-PtvStyleHome=true` 的影视桌面增加“首页／直播／应用”三个分页。直播画面、频道列表、线路切换和源配置都在本应用进程内完成，不启动天光云影或外部播放器。当前版本为 25 / 3.0-living.8.1-preview。

## 使用

1. 打开“直播 → 直播源设置”，选择“添加订阅地址”或“粘贴 M3U／TXT 频道列表”。填写名称和自己的频道列表；地址方式接受 HTTP／HTTPS。应用不附带电视台播放地址。
2. 顶部源名称用于切换订阅；分组选择器包括全部、收藏和源中的分组。点击频道立即播放，长按频道收藏／取消收藏，也可使用画面下的收藏按钮。
3. 选中画面按确认键进入全屏；全屏上下换台、左右换线路，确认或返回键回到选台。再次返回回到桌面首页。画面下的线路按钮可手动选线，重试按钮重新尝试当前线路。
4. “直播源设置 → 管理已有直播源”可编辑或删除源；“刷新频道”立即重新读取当前订阅。普通进入优先使用六小时内的有效缓存，刷新失败保留最近有效频道并提示。
5. 也可将 M3U／TXT 文件复制到本应用外部私有目录的 `files/live-tv-imports/`，在“直播源设置 → 导入频道文件”选择文件。导入后在应用内保存副本，播放不依赖电脑或该文件继续存在。

订阅、粘贴列表、频道收藏和最后播放频道保存在本应用私有目录。普通升级保留；卸载／清数据会删除。**不会自动读取已安装天光云影的私有配置**，需要在本分页重新导入订阅地址或粘贴频道列表。不要把带令牌的地址和私人订阅提交到仓库。

## 源与播放范围

- M3U 支持 EXTINF 名称、group-title 分组（分号多分组）、多线路合并、User-Agent／Referer、EXTVLCOPT 请求头和 KODIPROP manifest_type。TXT 支持 `分组,#genre#`、`频道,地址`，同频道或 `#` 分隔的线路合并。
- 播放采用 Media3 1.8.1，接入 HTTP(S) 常规视频流／HLS／DASH、RTSP 和 UDP。音视频编码仍由设备能力决定。URI 无扩展名的 HLS 可在 M3U 中指定 `#KODIPROP:inputstream.adaptive.manifest_type=hls`。
- APTV 的 `add.aptv.app/` 导入包装和 `gh.aptv.app/` 镜像包装会转换回原始订阅 URL；`http-user-agent`／Referer 保留。无扩展名的 HTTP 地址遇到容器格式不支持时，只重试一次 HLS，不将网络错误变成循环重试；例如 PHP 跳转到 M3U8 的线路可继续使用稳定的原地址，而不保存临时签名链接。
- 单次连接或持续缓冲超过 15 秒，尝试同频道下一条未尝试线路；所有线路失败后停止，等待用户重试。保存上次成功线路；不用无限重试循环占用网络。
- 当前没有移植 WebView 网页嗅探、JavaScript 转换、IJK／GSY 内核、allinone 服务、节目单和回看。频道列表中不支持的协议会过滤；只包含不支持地址的列表显示加载失败。普通直连源的播放、选台和源配置已整合，不能把它表述成天光所有功能完全移植。
- 列表上限 2 MiB、5000 频道、每频道 16 条线路、20 个源；有界请求和重定向，保留系统 TLS 校验。HTTP 明文仅由显式影视构建启用，以支持用户的局域网／IPTV 源。源数据不进入公开日志。

播放／连接时保持亮屏并暂停桌面的闲置时钟；离开直播分页、切换到别的应用或销毁桌面会释放播放器和音频焦点。全屏仅把同一个播放控件移动到本 Activity 的覆盖层，返回时保留播放实例。动态壁纸在直播页暂停，避免同时占用解码器。

## 来源

基于原作者公开的 [天光云影 feature/ui](https://github.com/yaoxieyoulei/mytv-android/tree/00893f81017efca8b1c1da6a842b5e4d432597f5)，固定提交 `00893f81017efca8b1c1da6a842b5e4d432597f5`，MIT 许可见 [MYTV-ANDROID.txt](../licenses/MYTV-ANDROID.txt)。

| 本地文件 | 适配来源 |
|---|---|
| LivePlaylist.java | core/data/.../repositories/iptv/parser/M3uIptvParser.kt、TxtIptvParser.kt、IptvParser.kt 的解析与频道合并逻辑，改写为 Java 并增加边界及请求头处理 |
| Media3LivePlayback.java | tv/.../ui/screensold/videoplayer/player/Media3VideoPlayer.kt 的 Media3 初始化、显示绑定、请求头与释放路径；按本项目收敛依赖 |
| NativeLiveTvPage.java | tv/.../ui/screensold/main/components/MainContentState.kt 的频道／线路选择、上次播放和失败换线路行为；分页、遥控器界面及生命周期为本分支实现 |
| LiveTvSources.java | 参考 IptvRepository.kt／Configs.kt 的源列表与缓存方式；使用本项目独立的私有配置和原子缓存实现 |

未复制上游 MainActivity 的进程退出、自动更新、开机启动、服务和全局设置，不依赖原应用安装或运行。没有打包上游图片、默认直播源、私人 APK 或原生解码库。

## 构建与验收

```sh
sh launcher/gradlew -p launcher --no-daemon -PtvStyleHome=true -PlauncherApplicationId=com.gathin.tvhome.tvstyle testReleaseUnitTest lintRelease assembleDebug assembleRelease
python scripts/check_apk_size.py --tv-style
```

播放器源码和依赖只在显式影视构建编译；标准桌面继续使用其离线构建路径及 768 KiB 体积预算。直播构建单独使用 4 MiB Release 预算；Debug 包不按该预算衡量。CI 工作流已配置分别检查两种构建，本轮结果为本地验证。

源码测试覆盖频道解析、配置保留、无效订阅不覆盖旧缓存、切源失效缓存、页内设置和全屏返回、失败换线路及旧回调失效。Robolectric 使用假播放器验证生命周期，不代表硬件解码／电视实播成功。

2026-11-29 本地验证：直播构建 365 项测试，363 通过、2 项按既有条件跳过；其中新增 17 项直播测试全部通过。标准构建 348 项测试，346 通过、2 项跳过。两种构建的 lint 均无 Error／Fatal，保留既有及建议性 Warning／Hint；Debug／Release 构建通过。标准 APK 无 INTERNET 权限且不包含 Media3，低于 768 KiB；直播 Release 低于独立的 4 MiB 预算。源公开预检和 7 项公开导出测试通过。

原生布局测试已渲染 1920×1080 的测试频道界面，并检查画面全屏和返回后的尺寸；图中使用假播放器并明确标注“非电视实播”。安装包随附天光 MIT 和 Media3 Apache-2.0 许可。上述初版构建阶段未安装电视；后续实际安装结果见下节。

## APTV 兼容与本机安装（2026-11-29）

25 / 3.0-living.8.1-preview 增加 APTV 导入包装解析、应用内频道文件导入，以及无扩展名 HLS 的一次格式回退。新增 5 项测试，本地共 370 项，368 通过、2 按既有条件跳过，lint 无 Error／Fatal，Release 构建及 4 MiB 预算通过。此修订只涉及可选直播模块。

按用户明确要求备份后，用原试用版签名覆盖安装。MiTV-MFTR0 / Android 14 上导入用户提供的 APTV 清单转换结果：120 条中保留 119 条，67 条保留指定 User-Agent 并显式标记 HLS；1 条 RTMP 不支持而排除。转换文件和原始清单仅保存在本机私人维护目录及应用配置中，不随公开源码分发。

已在同一应用内看到 CCTV-1 综合的真实台标和连续节目画面，并确认 1920×1080 全屏显示。早期公开源的误标地方台和测试信号图不计为央视播放通过。安装前的 23 版 APK、可读取的外部配置和后续 24 版 APK 均在本机保留，原 Home／无障碍／监听／屏保设置保留。全部频道逐项可用性、实际声音、实体遥控器、待机恢复和长期稳定性仍为 `not_tested`。
