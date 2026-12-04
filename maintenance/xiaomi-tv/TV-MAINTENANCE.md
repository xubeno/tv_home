# 小米电视桌面维护与恢复

更新日期：2026-12-05（北京时间）。供本人和后续会话使用；本文件优先于各目录中早期试验的 README。用户要求删除的最早桌面方案及其试用材料不再纳入维护范围。

## 2026-12-05 当前默认桌面33版：VPN已合进同一APK

按用户明确要求将VPN合进桌面安装包，实际默认包已同签名升级至 **com.ts.launcher，33 / 3.0-living.11-preview**。当前APK包含MainApplication、VPN后台服务、订阅与四个电视页面，盾牌直接打开包内Activity；实际运行服务为 `com.ts.launcher/com.github.kr328.clash.service.TunService`。不再依赖独立`org.cleantv.clash`，其用户0安装包已用设备端 `cmd package uninstall -k` 移除，私有数据保留供同签名回退。应用列表不应再出现其Clash Meta横幅。用户亲自确认了归属com.ts.launcher的新VPN授权。

已通过桌面私有导入通道迁移“电视配置”备用文件和“电视订阅”URL，每天更新保留，自动组选中真实可用节点。合包Google／YouTube首次检测HTTP 204，约209／171ms；移除独立包后再测仍均HTTP 204，约66／66ms。盾牌小圆点已删除，连接时只将中间的勾改为原绿点的绿色，轮廓保留灰色／焦点样式，断开后勾恢复灰色。没有开机连接。合并前VPN已断开，本轮连接测试后按此原状态收尾。

原65个桌面外部文件逐字节相同，默认Home、HOME角色、屏保、无障碍、停用包与boot_count一致，未重启、root或清桌面数据。合包390项桌面回归388通过／2跳过、5项VPN策略测试全通过、lint无Error/Fatal；标准361项359通过／2跳过且原768KiB预算通过。合包签名APK104985150字节，使用单独128MiB预算；GPL模块许可及固定来源说明已包含在APK，非调试签名与实际32版一致。首个中间包许可说明资源未打入，补齐后完整复核并覆盖安装，最终校验均通过。未提交、推送或发布。

**今后本机更新必须使用 `-PtvStyleHome=true -PtvVpnEmbedded=true -PtvVpnSource=经过prepare_embedded.py准备的上游绝对路径 -PlauncherApplicationId=com.ts.launcher`，并沿用原生密钥；不能把未启用内置VPN的普通影视包覆盖当前包。** 标准构建和独立客户端仅作其他变体，不代表本机当前使用方式。合包直接链接GPL模块，组合APK按GPL-3.0提供并保留桌面MIT署名；来源、脚本和边界见 `integrations/clashmeta-tv/README.md`。

本轮私有依据在 `cleanyourtv-living/private/vpn-embedded-20261205/`：`before/`含实际32版桌面、独立客户端APK和外部文件基线；`launcher-v33-embedded-signed.apk`为最终合包，`build-verification.json`／`verification.json`、lint、构建日志和screens为结果。`verify-sign.py`在包名、服务、无独立别名、许可资产、原证书和全部检查通过后才输出最终签名包；执行安装须保留`set -e`以确保失败即停。完整订阅与令牌仍只在忽略的private目录／电视私有数据内。实体遥控器、待机、重启、断电启动与长期稳定本轮仍not_tested。

## 2026-12-05 历史：32版与独立电视网络客户端

实际默认 Home 仍为 `com.ts.launcher/com.gathin.tvhome.MainActivity`，已使用原生密钥原位升级至 **32 / 3.0-living.10-preview**。新加右上角齿轮左侧的小盾牌，打开独立 `org.cleantv.clash`（电视网络）快捷面板；客户端为 **21103601 / 2.11.36-tv.1**，最终安装非调试 Release，和桌面使用同一证书。没有安装 Companion，没有更新已停用的独立桌面预览，没有 root、卸载、清数据、改 Home 或重启。

用户确认采用右侧快捷分组面板，以及小米原生设置风格的网络状态、线路选择、订阅管理、更多设置四个全屏分类。客户端基于固定 Clash Meta v2.11.36 源码与校验过的官方 ARMv7 原生库，独立 GPL 包；桌面入口保持 MIT，仅显式 Activity、Android VPN 状态和同签名待机提示。分组读取真实配置，子分组可长按进入；节点延迟按100／200毫秒阈值显示绿／黄／红，未知与超时灰色。用户明确不要开机连接：启动广播不执行连接，同一启动周期内手动开启的会话才允许待机恢复；待机／重启尚未实测。

私人证据在 `cleanyourtv-living/private/vpn-integration-20261204/`，含 `before/launcher-before.apk`（实际31版）、65个外部文件备份、基线、最终签名 APK、截图、构建和验证 JSON。升级后65个文件逐字节相同，默认 Home、HOME角色、屏保、无障碍、通知监听、停用包与boot_count一致；仅新增电视网络客户端。私有偏好留在电视中，没有声称已全量导出。收藏和影视卡在实机截图保留。回退需要兼容签名和系统版本检查；不要为安装旧低版本APK卸载桌面或清数据。

影视390项测试388通过／2跳过，标准361项359通过／2跳过，两套lint无Error/Fatal；客户端5项策略测试及Release lint通过。标准APK773897字节低于768KiB，影视unsigned1835184字节低于4MiB。439文件公开预检通过，未提交、推送或发布。ADB方向键验证了首页→应用→盾牌→快捷面板、真实子分组和页面显示；实体遥控器、待机唤醒、重启、断电及长期稳定仍not_tested。

用户最初的私人文件包含90个SS＋obfs节点、21个手动策略组、4282条规则，YAML与电视实际内核校验通过。用户亲自确认Android首次VPN授权。原文件的 `dns.proxy-server-nameserver` 与自身监听相同，均为 `127.0.0.1:7874`；另存电视副本仅将节点DNS改为223.5.5.5／119.29.29.29，原附件不改。修正前后默认节点Google／YouTube均未连通；电视端初始重复测试副本已清理，修正文件保留作备用。

随后用户改用另一条HTTP订阅。电视在未连接VPN时已直接下载、校验、启用；包含39个代理条目（36 VLESS／2 Hysteria2／1 SS，含订阅信息占位项）、3个策略组（手动／自动测速／回退）及516条规则。订阅名为“电视订阅”，每天更新已保存；主组使用自动选择，实测自动选中“新加坡备用”，延迟约294ms。Google／YouTube分别返回HTTP 204，约216／180ms。受DUMP权限保护的私有`/subscription`管道用于填写地址，没有令牌Intent或共享存储。当前保留新订阅为启用配置并连接，未开启开机连接；全体节点、Hysteria2逐节点握手、影音吞吐及实播没有因此宣称通过。完整配置、订阅地址、令牌与节点凭证只在忽略的private目录／电视应用私有目录，不复制到公开文档。

当前实际选中节点协议为Hysteria2；VLESS配置校验通过，未把这次HTTP响应写成全部VLESS节点握手通过。结束时已针对实际原生桌面的完整CleanReceiver组件调用end-maintenance，keep_adb核验为false，其余守护状态一致，系统ADB调试开关未改。最终公开允许文件与所用订阅令牌／原文件节点密码的交叉检查为零匹配。

## 2026-12-02 腾讯与优酷播放历史获取

已验证腾讯电视云端历史 API，使用电视已有会话在内存中请求，返回 320 条、`has_next=false`；优酷通过客户端 `history_list?count=200&from=home` 取到 77 条保存的云端缓存／本地记录。腾讯共享存储的 6 个 `.xlog` 也可读，已成功解压并提取最近观看字段；其私有数据库仍拒绝 ADB 访问，不能混称为已读取 SQLite 历史库。哔哩哔哩按用户要求暂缓。

后续复用先读 [播放历史获取方法](PLAYBACK-HISTORY.md)：包含腾讯本地日志读取、内存解压与字段提取、云端 `reqjson` 表单／只读命令、Cookie 内存使用方式，以及优酷正确 URI、重复 Cursor 输出去重与缓存限制。脚本和结果保留在本机被忽略的 `cleanyourtv-living/private/playback-history-20261202/`，不把凭证或原始日志复制到公开文档。本次取数未接入桌面功能；Home、已有设置与应用数据保留，临时工具已清理。

## 2026-11-30 历史状态：默认Home为31版，过期推荐继续显示

按用户要求，先解决重开桌面先空白再出现本地内容的问题，再统一默认Home。当前系统默认Home、HOME角色与前台均为 **`com.ts.launcher/com.gathin.tvhome.MainActivity`，31 / 3.0-living.9.5-preview**。包含30版首屏缓存修复及31版过期推荐持续显示，电视／首页／应用三个分页齐全；菜单键设置、齿轮方向键路径、移除信号源、电影补足及6小时自动／手动不限时刷新保留。独立 `com.gathin.tvhome.tvstyle` 已停用（enabled=3），APK和全部数据保留，不再作为日常桌面。小米及旧山景包原停用状态保留。

2026-11-30已按用户要求取消推荐的24小时显示上限，单个平台刷新失败也保留旧片单和图片。原6小时自动／手动不限时刷新规则保留。默认包原生签名同签名更新到31版，57候选／56条显示；实机将checked_at临时设为72小时前再重建桌面，首帧18个APP／56推荐、195毫秒，完整读取仍56条，截图海报及电影卡正常。测试后片单逐字节恢复、六个收藏及顺序相同；68个外部文件哈希与系统状态核对一致。影视390项回归388通过／2跳过，标准361项359通过／2跳过，两套lint无Error/Fatal、APK预算通过，426文件公开预检通过。30版实际APK、31版APK与证据在 `cleanyourtv-living/private/stale-recommendations-20261130/`。未改电源策略，未测实体遥控器、待机、重启或断电启动。下述首屏性能与直播验收为此前30版记录。

**后续本机日常更新只认实际默认包 `com.ts.launcher`，使用原生签名同签名更新；不能只把新代码安装到独立试用包便认为默认桌面已升级。** 固件已验证直接将独立包设为Home不可靠，继续使用现有原生包名，无新增桥接或无障碍Home守护。切回当前完整桌面的 `recovery/use-custom-desktop.sh` 仍启用该原生包，不重装旧APK。

待机日志确认固件会结束第三方桌面进程；首屏已改为私有应用与图片快照先显示、后台核对与完整解码，并合并重复加载及优化去重。独立包两次关闭重开的缓存恢复228／222毫秒；原生包从首页ADB待机唤醒后进程由4415变4767，18个应用、55条节目缓存恢复276毫秒，当前12部电影。三个分页、最新6个收藏及顺序、主题和原直播文件均保留；原直播通过应用正常导入，实际观察到CCTV1节目画面，待机后仍能打开原频道。

此前30版独立及原生影视构建388项回归386通过、2跳过，lint无Error/Fatal；标准离线构建359项357通过、2跳过，APK770617字节低于768KiB，影视包符合4MiB预算。系统Home返回及从首页的ADB待机唤醒通过，未修改电源策略；实体遥控器、长时间待机、重启及断电启动未测。维护常开偏好已由end-maintenance设为false，电视调试开关未改。

两套原APK、外部数据、原生签名检查、迁移及最终 `validation.json` 位于 `cleanyourtv-living/private/default-home-v29-20261129/`（任务最初计划统一29版，实际最终30版）；性能与关闭重开证据在 `private/wake-content-20261129/`。这些目录被忽略，不公开。验收中若先打开系统设置再仅按Home留下该系统任务，固件清理第三方后可能恢复该设置任务；本轮已关闭临时测试任务，再从首页场景验收通过。

## 2026-11-30 推荐空白诊断与恢复

实际默认桌面仍为30版 `com.ts.launcher`，未更新APK。57条旧推荐最后校验于11月29日19:42，超过24小时后被过滤，实机日志18个APP／0条推荐。通过桌面现有“刷新影视推荐”手动请求一次，电视自行联网于11月30日20:10:58更新为57候选、去重显示56条；截图确认精选海报与电影卡恢复。此前未成功更新的具体原因无法从保留日志确定；源码失败后同样记录请求时间、可能等待6小时，但此项未被证明是本次历史触发原因。配置、Home与源码未改，未安装、清数据或重启。证据在 `cleanyourtv-living/private/recommendations-diagnostic-20261130/`。

## 较早维护记录（历史）

2026-11-29 设置入口修复：当前使用的 `com.gathin.tvhome.tvstyle` 已同签名更新至 **29 / 3.0-living.9.3-preview**。截图及按键复现确认旧分页左右键在“应用”处截断，导致无法选中齿轮；现在“应用”向右可到齿轮、向左可返回，首页／应用页按菜单键均能打开桌面设置。右上角信号源按钮及对应私有入口已移除。383项回归381通过、2跳过，lint无Error/Fatal；实机ADB菜单、方向键、确认、返回和信号源移除检查通过，应用页18张横幅内部区域逐像素一致。主题、影视缓存、直播导入文件及系统状态保留；默认Home仍为23版原生包，本轮只更新当前使用的独立影视包。28版实际APK、外部配置、前后截图与证据在 `cleanyourtv-living/private/settings-menu-20261129/`；实体遥控器、重启及待机未重测。

2026-11-29 17:54影视推荐更新：当前使用中的 `com.gathin.tvhome.tvstyle` 已从26版同签名更新至 **28 / 3.0-living.9.2-preview**，原电视／首页／应用分页保留。电影推荐原只有6部，原因是综合首页候选偏少且其他平台同片被去重；加入腾讯电影频道后，电视自行刷新并下载图片，当前去重后实际12部。手动“刷新影视推荐”不再限时，自动刷新仅在首页激活时检查6小时间隔；实机近期缓存自动进入首页未更新，随后手动刷新成功。381项回归379通过、2跳过，lint无Error/Fatal。主题、直播导入文件及系统状态核对一致；默认Home仍为下述 `com.ts.launcher` 23版，本轮未改变系统Home或更新该保留包。26版实际APK、外部配置及本轮证据在 `cleanyourtv-living/private/movie-minimum-20261129/`。实体遥控器、重启及待机未重测。

## 14:46首次设为默认及Google试装组件卸载（历史）

2026-11-29 14:46（北京时间），按用户要求将当前客厅桌面设为默认，并卸载此前试装的 Google 桌面及其配套 Play 组件。**最终系统 Home、HOME 角色和前台均为 `com.ts.launcher/com.gathin.tvhome.MainActivity`；界面为当前23版 / 3.0-living.7.2-preview。** 原 `com.gathin.tvhome.tvstyle` 试用包停用并保留全部数据；小米 `com.mitv.tvhome` 与更早的 `com.gathin.tvhome` 停用并保留安装及数据。

本机固件对试用包的标准 Home 设置返回 Success，HOME 角色也能改变，但实际 Home 解析仍为小米；仅停用小米后解析为系统 FallbackHome，仍不选试用包。因此沿用11月已验证的完整原生包名 `com.ts.launcher`，从当前相同源码使用 `-PtvStyleHome=true -PlauncherApplicationId=com.ts.launcher` 构建，以原生桌面原有签名同签名更新。没有使用历史失败桥接 APK，也没有启用无障碍 Home 守护。后续更新这个默认桌面必须使用原生签名，**不能使用独立 tvstyle 试用签名覆盖它**。

当前主题已原样复制，酒红黑3840×2160原图经既有壁纸页重新导入并应用，压暗仍0%；六个收藏与原顺序一致。影视缓存已先迁入；原生包首次启动初始化自己的同步偏好，正常联网更新为14:41的51条缓存（原为14:04的51条），随后核对无额外更新。已从原厂设置注入 Home，并在1秒和随后3秒分别核对前台为原生桌面；默认解析和角色一致，已 sync。无障碍、通知监听、屏保设置及 boot_count 前后不变。346项回归通过、2项跳过，lint无Error/Fatal。**实体遥控器、待机唤醒、完整重启及断电启动本轮未测试。**

已实际完整卸载 `com.google.android.tvlauncher`（Google 桌面）、`com.android.vending`（Play 商店）、`com.google.android.gms`（Play 服务）；包列表差异仅这三项。Google服务框架、Backdrop、Google语音搜索和旧Leanback桌面均未安装，没有将“原本不存在”记为卸载成功。

本轮证据与备份在 `cleanyourtv-living/private/default-home-20261129/`，该目录被Git忽略：`before.json`、`google-removal.json`、`retained-native-before.apk`、两套外部主题备份、`living-native-v23.apk`、`native-apk.json`、`validation.json` 和 `final-home.png`。应用私有偏好及私有图片仍保留在各原应用中，未导出全量私有数据。回小米仍使用根入口 `recovery/use-xiaomi-desktop.sh`；切回当前新版默认桌面使用 `recovery/use-custom-desktop.sh`，它现在启用的是更新后的23版原生桌面。以下“未改默认Home”等描述均为各次更新当时的历史状态。

2026-11-29 搜索分页移除：独立 `com.gathin.tvhome.tvstyle` 已同签名更新至23 / 3.0-living.7.2-preview。顶部仅保留“首页、应用”，旧搜索页保存状态恢复首页。348项回归中346通过、2项条件跳过，lint无Error/Fatal，实机ADB页面切换、左侧边界、上下导航与返回首页检查通过。已有22版APK保存在 `cleanyourtv-living/private/home-label-cleanup-20261129/living-label-cleanup-v22.apk`；新包与验证在 `cleanyourtv-living/private/remove-search-tab-20261129/`。本轮未导出额外设备快照，未改系统Home或桌面配置；实体遥控器和重启未重测。

2026-11-29 首页文字简化：独立 `com.gathin.tvhome.tvstyle` 已同签名更新至22 / 3.0-living.7.1-preview。按用户最新要求，喜欢的App下方名称隐藏；顶部精选标签只显示精选电影／精选剧集，不再拼接平台；电影和其他视频卡片移除来源行，只保留片名，相应占位同步收紧。347项回归中345通过、2项条件跳过，lint无Error/Fatal；实机UI、滚动后片名与来源检查、ADB导航和简介通过。主题、片单、系统状态相同，应用页18张卡片内部逐像素不变。21版实际APK、改动前差异和验证在 `cleanyourtv-living/private/home-label-cleanup-20261129/`；实体遥控器和重启未重测。

2026-11-29 沉浸海报首页：按用户确认的预览，独立 `com.gathin.tvhome.tvstyle` 已同签名更新至21 / 3.0-living.7-preview。海报仅在右上角局部露出，以左侧／底部透明蒙版融入酒红黑壁纸，顶部补强衰减保证时钟与设置图标清楚；左侧显示影片信息，下方依次为喜欢的App、电影推荐、剧集与视频推荐，App名称常显。347项测试中345通过、2项条件跳过，lint无Error/Fatal。实机截图、ADB上下导航、加号向上、简介及页面切换检查通过；应用页18张卡片内部逐像素不变，主题和系统状态不变。片单按既有1小时规则从13:04刷新为14:04缓存。备份20版实际APK、原源码差异及全部验收位于 `cleanyourtv-living/private/corner-home-20261129/`；实体遥控器和重启未重测，默认Home仍小米。

2026-11-29 首页分类栏调整：独立 `com.gathin.tvhome.tvstyle` 已同签名更新至20 / 3.0-living.6.2-preview，移除“全部分类／玄幻／仙侠”等整条类型筛选栏及42dp占位；电影推荐紧接精选大图。346项回归中344通过、2项条件跳过，lint无Error/Fatal。实机截图与ADB导航、简介打开通过；主题JSON、片单缓存与系统Home等状态前后相同，当前酒红黑壁纸保留。原安装包与验证位于 `cleanyourtv-living/private/remove-home-genres-20261129/`；实体遥控器及重启未重测。

2026-11-29 壁纸更新：按用户附件，已在独立 `com.gathin.tvhome.tvstyle` 的壁纸页经系统照片选择器导入3840×2160深酒红黑柔和渐变并应用，壁纸压暗为0%。主题JSON未改，系统默认Home仍小米。当前画面和恢复依据见 `recovery/wallpaper-applied-20261129/validation.json` 与 `final-home.png`；原选择是内置“深红渐变”，在壁纸页重新选择即可回退。此更新仅涉及试用桌面的壁纸。

2026-11-28 新增独立“客厅桌面 · 试用版” `com.gathin.tvhome.tvstyle`，基于本地 CleanYourTV 源码，原生主入口 `com.gathin.tvhome.MainActivity` 直接绘制 Android TV Home 风格界面。默认 Home/角色仍为小米，旧 `com.ts.launcher` 和 `com.gathin.tvhome` 的启用状态与数据未改。不是 Google APK 改包，无 Google 服务依赖；不要用此试用版的签名覆盖旧桌面。

最新影视版为versionCode15 / 3.0-living.3-preview，已原位更新到同一试用包。精选大图、电影与电视剧海报、简介评分、分类及影片搜索保留；豆瓣公开资料改为电视端实时请求并落本地缓存。按用户最新要求，最短请求间隔1小时，开始请求前保存时间，失败或进程重开也不会立即重试；新请求未完成或失败时显示旧缓存。设置中的手动刷新同样遵守1小时限制。当前20条资料已实际由电视请求成功；“打开视频应用”仍是应用入口，不代表影片直达播放。

最新APK、前后片单、请求日志及验收位于 `recovery/tv-style-live-20261128/`，上一版手动缓存材料保留于 `recovery/tv-style-media-20261128/`，原首版与独立预览签名保留于 `recovery/tv-style-preview-20261128/`。各版使用同一试用签名，不能用于覆盖旧桌面。影视构建显式合入INTERNET权限，标准离线桌面仍不申请；默认Home未变。

打开试用版：`adb -s 192.168.2.120:5555 shell am start -n com.gathin.tvhome.tvstyle/com.gathin.tvhome.MainActivity`。本次只验证并行试用，不代表已接管开机或默认 Home。详情见最新目录 README；实体遥控器、HDMI及重启未验收。

2026-11-28试装历史（相关试装包已于2026-11-29按用户要求卸载）：当时 Android TV Home、Play服务与Play商店曾保留；框架未装入、商店不可用，不得称完整GMS安装成功。新桌面本身不依赖这些服务。当前安装状态以本节开头的卸载核验为准。


2026-11-17 22:49，用户要求恢复小米默认桌面并备份以便以后换回。已通过 ADB 恢复，默认 Home、角色、前台均为小米 `com.mitv.tvhome/.MainActivityUserMode`。`com.ts.launcher` / `com.gathin.tvhome` 均停用且保留应用数据。小爱无障碍服务保持原样。

已备份电视实际 APK（643077 字节，SHA-256 `db0c1cd3403626f1c8a3a15dfc8946ee40000a4f37810b362d17c80f906e4299`）、外部主题、壁纸、上传图片及恢复前状态；私有偏好与私有图片保留在电视中，并非已导出的全量备份。已实际测试“完整自定义 → 小米”往返切换并检查截图，最终停留原厂办公模式。实体遥控器和重启未重测。

以后换回**本次完整自定义桌面**运行 `sh maintenance/xiaomi-tv/recovery/use-custom-desktop.sh 192.168.2.120:5555`；再次回小米运行同目录 `use-xiaomi-desktop.sh`。两个新入口已实机验证。旧 `restore-previous-desktop.sh` / `enable-living.sh` 恢复的是更早的旧守护方案，不用于本次换回。

详细备份范围、冲突处理、切换命令与验收见 [本次恢复记录](recovery/restore-stock-20261117-224632/README.md)。**下方“设备与当前方案”及试验描述保留恢复前历史，当前状态以本节为准。** 后续会话先读本节，不要根据旧表误以为自定义桌面仍在接管。

## 固定保存位置

说明与操作日志固定保存在 `maintenance/xiaomi-tv/`；恢复工具及全部配套资料固定保存在其下 `recovery/`。原 `tv-launcher-backup/` 已迁出并移除，不能再使用历史日志中的旧路径。

```text
maintenance/xiaomi-tv/
├── README.md
├── TV-MAINTENANCE.md
├── SESSION-OPERATIONS-2026-11-16_17.log
├── MIGRATION-2026-11-17.json
└── recovery/
    ├── restore-previous-desktop.sh
    ├── restore-xiaomi.sh
    ├── enable-living.sh
    ├── backups/
    ├── full-native-home-trial/
    ├── signing.json
    └── launcher-signing.p12
```

恢复脚本的项目根目录推导，以及签名配置里的密钥文件路径，均已随迁移调整。迁移只操作电脑文件，没有执行电视恢复。历史日志保留当时的旧路径，迁移记录追加在日志末尾；今后以本说明中的新命令为准。

## 后续会话先读这里

可以把下面这段发给新会话：

> 请先读取 `/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/TV-MAINTENANCE.md`。完整操作记录是同目录 `SESSION-OPERATIONS-2026-11-16_17.log`。电视当前采用完整桌面原生接管 Home，包名 `com.ts.launcher`；不要安装失败的桥接 APK，不要运行历史目录里的恢复脚本。先确认我这次要恢复小米桌面、恢复旧守护和三连 Home，还是继续诊断启动图标延迟，再执行对应的根目录入口。

本次文档整理没有执行恢复、安装、重启或修改电视。整理时再次尝试 ADB 连接，端口拒绝连接，故下表是最后成功实机核验的状态，不是假定当前已重新读取。

## 设备与当前方案

| 项目 | 最后核验状态 |
| --- | --- |
| 设备型号 / 固件 | MiTV-MFTR0 / OS3.0.28.0.UFTMATV |
| 系统 | Android 14 / API 34，ARMv7，界面 1920×1080 |
| ADB 地址 | `192.168.2.120:5555`；网络变化时以电视实际地址为准 |
| 当前桌面本体 | `com.ts.launcher`，完整桌面自己绘制界面 |
| 完整 Home 组件 | `com.ts.launcher/com.gathin.tvhome.MainActivity` |
| 系统 HOME 角色 | `com.ts.launcher` |
| 小米原桌面 | `com.mitv.tvhome`，停用但保留安装及数据，enabled=3 |
| 旧山景桌面 | `com.gathin.tvhome`，停用但保留安装及数据，enabled=3 |
| 新桌面启用状态 | enabled=0，即清单默认启用；不要误认成停用 |
| 自定义 Home 守护 | 当前不参与，无桥接入口，无自定义 Home 无障碍接管 |
| 三连 Home | 当前原生方案不启用；恢复旧守护方案后可用 |
| 原厂小爱无障碍 | `com.xiaomi.voicecontrol/.VoiceAccessibilityService` 保留 |

普通 App 内按 Home、实体遥控器 Home、待机唤醒，以及一次完整系统重启后的原生 Home 已通过。最后启动核验 boot_count=578，读取启动时长约 174 秒时确认已重启；稍后的状态文件记录约 232 秒。山景壁纸及横幅保留，主题文件哈希一致。

仍有一个待处理问题：用户反馈**完整重启后先只有酷喵，约三四秒后其他应用才齐全**。尚未修复，不要把“主题保留通过”理解为“启动首屏完整通过”。断电冷启动、真实 HDMI 播放、长期稳定性未完成验收。

## 最新设置入口更新

### 最新安装：独立壁纸页

**最新入口调整（2026-11-17）**：静态图片目录为 `/data/user/0/com.ts.launcher/files/static-wallpapers/`。现在“选择自己的图片”直接浏览这个目录中的内置、导入及缓存图片，不再仅限小米原生五张；右上“静态壁纸”保留显示但不响应点击，遥控器跳过它。当前APK为 [wallpaper-folder.apk](recovery/wallpaper-folder-2026-11-17/wallpaper-folder.apk)，备份及验证见 [入口调整记录](recovery/wallpaper-folder-2026-11-17/README.md)。下方原厂五张资源浏览记录按历史保留。

**最新图片浏览页（2026-11-17）**：“选择自己的图片”现在先打开本地统一风格的新页面，展示小米原厂图库的五张原生壁纸。已通过公开资源API定位到 `com.mitv.gallery:raw/wallpaper_1`～`wallpaper_5`，不再依赖原厂页面写出的受保护文件，也不新增相册读取权限。确认图片仅返回壁纸预览，最终按“应用壁纸”保存；其他图片通过新页面右下角“从其他位置选择”。最新包为 [wallpaper-gallery.apk](recovery/wallpaper-gallery-2026-11-17/wallpaper-gallery.apk)，来源、备份与验收见 [本轮记录](recovery/wallpaper-gallery-2026-11-17/README.md)。此前原生入口回传试验的失败记录按历史保留，不适用于本轮公开资源读取方案。

原厂五张壁纸接入试验已按用户要求取消（2026-11-17）：原厂选择后只写共享文件，不回传图片；当前桌面读取该文件被 EACCES 拒绝。未扩大权限，已逐字节核验恢复原安装包，壁纸及15%压暗保留。不要安装 xiaomi-picture-picker-2026-11-17 中的 probe APK。详见该目录 diagnosis.json。

**后续样式与清晰度更新（2026-11-17）**：已按设计图调整右侧按钮、矢量小图标、虚线选图按钮、浅蓝应用按钮、缩略图选中标记；更多图片入口在右侧标题“静态壁纸 >”。最新安装包为 [wallpaper-style.apk](recovery/wallpaper-style-2026-11-17/wallpaper-style.apk)，备份与验证见 [本轮记录](recovery/wallpaper-style-2026-11-17/README.md)。内置壁纸与新导入支持最高4K，缩略图按实际像素加载。系统实测只提供1920×1080 UI模式、320 DPI，未改全局分辨率，**不是原生4K桌面验收**。原选图及明暗保留，299项测试和lint通过。下方初版壁纸页记录按历史保留。

2026-11-17 已按用户确认的独立页面方案安装。右上角 **桌面设置 → 桌面壁纸** 可预览、更换内置静态壁纸、从系统照片选择器导入自己的图片，并调节 0–90% 压暗；返回取消，应用后保存。当前为 **晨雾山峦 / 15% 压暗**，保存在应用私有目录和偏好中。原外部红黑壁纸及主题 JSON 保持不变。当前 APK 为 [wallpaper-page.apk](recovery/wallpaper-page-2026-11-17/wallpaper-page.apk)；备份、入口、回退及验收见 [本轮记录](recovery/wallpaper-page-2026-11-17/README.md)。298 项测试及 lint 通过，ADB 真实选图、导入、明暗、取消和保存重开验证通过；Home、小爱、屏保未变，实体遥控器与重启未重测。下方设置图标版本及红黑壁纸记录按历史保留。

2026-11-17 最终按用户纠正：右上角恢复桌面设置，文字缩短为“桌面设置”；应用区已有的“设置”齿轮打开小米原厂设置。移除底部“添加应用”卡片，保留顶部应用库。主题启用 `native_settings_tile=true`，移除上一轮 `native_settings_button`，`launcher_settings_button=true`、`show_library_pill=false`、`library_button=true`。293 项测试及 lint 通过。备份、当前 APK 与验证记录见 [settings-tile-2026-11-17](recovery/settings-tile-2026-11-17/README.md)。上一轮顶部原厂入口已撤回；其历史记录留在 settings-button-2026-11-17。实体遥控器及重启未重测。

## 最新外观更新：深红黑静态壁纸

2026-11-17 已按用户参考图，把当前原生桌面的山景替换为深红到黑色的柔和渐变。当前壁纸是 1920×1080、约 108 KB 的单张静态 JPEG；动画及高级效果继续关闭，横幅、布局和 Home 接管不变。

记录与回退素材位于 [wallpaper-red-black-2026-11-17](recovery/wallpaper-red-black-2026-11-17/README.md)，包括新图、旧图、实际截图及生成提示词。已通过 provider 回读核对新壁纸，确认主题 JSON 字节未变、系统 Home 未变，实际截图检查通过。本次没有重新执行系统重启；通过 Activity 重建触发已有启动壁纸缓存更新，不声称已独立读取私有缓存验证。

旧守护包的数据未改；恢复旧方案后仍显示其原有山景。下文的系统重启及旧壁纸哈希记录是此前验收证据。

## 打开 ADB

在当前桌面，打开应用区的“设置”齿轮 → 小米原厂设置 → “账号与安全” → “ADB 调试”。右上角“桌面设置”管理当前桌面；长按右上角 → “原生设置”也可进入原厂设置。

电脑和电视需在同一可互通网络；电视调试已开启并完成授权，电脑有 `adb`、`python3`：

```sh
adb connect 192.168.2.120:5555
adb -s 192.168.2.120:5555 get-state
```

本固件完整系统重启后可能自行关闭 ADB，需要重新打开。用户已明确选择维护期间保持 ADB 开启；不要反复要求关闭，也不要为了连接失败删除电脑 ADB 密钥。日常桌面运行不依赖电脑或 ADB。

## 恢复操作：只使用 recovery 根目录入口

### 1. 当前原生接管 → 旧山景桌面及三连 Home

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/restore-previous-desktop.sh' '192.168.2.120:5555'
```

这个入口先启用小米原桌面，再停用当前 `com.ts.launcher`，启用旧 `com.gathin.tvhome`，将系统 Home 恢复为小米，恢复旧守护与自身无障碍成员，并核验守护 enabled/bound。保留应用数据及后来添加的小爱等其他服务。

旧方案中约两秒内连按三下实体 Home，可在小米与山景桌面双向切换；切换方向之间等待两秒。恢复流程在原生接管前实际执行通过；此前失败试验回退后，用户也确认三连双向切换正常。旧方案仍有待机唤醒先显示小米桌面的限制。

### 2. 完全恢复小米原桌面

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/restore-xiaomi.sh' '192.168.2.120:5555'
```

先撤销当前原生接管，再按最初安装快照撤销旧守护、通知监听、权限及 AppOps 增量，最后停用旧山景桌面并按 Home。两套本地桌面均保留应用与数据，不卸载其他应用。存在固件、设备或后来设置冲突时脚本会停止，应读取具体错误，不要绕过校验。

原始完整恢复曾实际执行并核验成功；当前根入口已串接原生接管回退。**没有为本次编写文档再次执行恢复。**

### 3. 已完全恢复小米后，再启用旧山景桌面及三连 Home

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/enable-living.sh' '192.168.2.120:5555'
```

该入口会重新执行 `setup-home --profile xiaomi-mftr0-os3.0.28-local`，配置旧方案所需权限、AppOps、通知监听与守护。**完全恢复小米后要用这个入口重新启用旧方案**；上一节的 `restore-previous-desktop.sh` 面向撤销原生试验，不负责重建被完整恢复撤销的全部 AppOps。

三个脚本的第一个参数均可替换为新 ADB 地址。它们依赖当前源码、原始快照和原包仍在；不要只复制一个 `.sh` 到另一目录后运行。

### 恢复后怎样验收

先检查脚本是否成功结束和 Home/守护核验结果，再用实体遥控器从设置及一个 App 按 Home。恢复旧方案后另测三连 Home 双向切换；完全恢复小米后应回原桌面。ADB 注入 Home 不能替代旧无障碍方案的实体按键验证。

## 只读状态检查

这些命令不会改变配置：

```sh
adb -s 192.168.2.120:5555 shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
adb -s 192.168.2.120:5555 shell cmd role get-role-holders --user 0 android.app.role.HOME
adb -s 192.168.2.120:5555 shell settings get secure enabled_accessibility_services
adb -s 192.168.2.120:5555 shell settings get global boot_count
adb -s 192.168.2.120:5555 shell cat /proc/uptime
```

当前原生模式期望 Home 为完整组件 `com.ts.launcher/com.gathin.tvhome.MainActivity`。旧守护模式则期望系统 Home 为 `com.mitv.tvhome/.MainActivityUserMode`，再另核验旧守护。不要只看画面就判断系统接管方式。

## 关键文件与依赖

下表日志位于本文件同目录；其余相对路径均相对于固定恢复目录 `/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery`：

| 路径 | 用途 |
| --- | --- |
| `SESSION-OPERATIONS-2026-11-16_17.log` | 按时间记录会话内工具输入、返回结果、用户反馈；依用户要求排除最早弃用方案 |
| `restore-previous-desktop.sh` / `restore-xiaomi.sh` / `enable-living.sh` | 当前应使用的三个根入口 |
| `full-native-home-trial/restore.py` | 撤销原生接管，恢复旧方案；校验设备及固件 |
| `full-native-home-trial/before.json` | 原生接管前精确快照，恢复脚本依赖 |
| `backups/*/installation.json` | 最初旧守护安装快照，完整恢复依赖 |
| `full-native-home-trial/final-verification.json` | 最后成功实机核验的 Home、角色、包状态、主题哈希、小爱开关 |
| `full-native-home-trial/validation.json` | 普通启动、Home、待机、重启、主题修复与语音的证据状态 |
| `full-native-home-trial/final-after-reboot.png` | 修复后重启截图，证明稍后主题和横幅保留；不能证明开机第一帧完整 |
| `full-native-home-trial/restore-verification.json` | 原生接管前旧方案回退验证 |
| `full-native-home-trial/full-native-boot-theme-fix.apk` | 当前安装的完整原生桌面，包含启动主题修复 |
| `full-native-home-trial/config-with-boot-cache.json` | 当前主题副本，包含 `early_boot_theme_cache=true` |
| `full-native-home-trial/wallpaper.jpg` | 实际山景壁纸备份 |
| `cleanyourtv-living-trial.apk` | 旧包 `com.gathin.tvhome`，不要与新原生包混淆 |
| `home-return-fix/` | 旧守护从 App 按 Home 闪小米的修复与待机诊断 |
| `banner-update/` | 静态封面更新前后记录 |
| `theme/` | 初始静态主题、壁纸及来源 |
| `signing.json` / `launcher-signing.p12` | 同签名升级必需，只在本地私有目录使用，不将密码写入交接日志 |

源码目录：`/Users/beno/Documents/GitHub/Raft_Test/cleanyourtv-living`。恢复脚本导入其中 `custom-tools/clean_tv.py`，完整恢复及再启用还用到 `custom-tools/clean_install.py`。固定目录 `maintenance/xiaomi-tv/` 内含说明、日志、恢复工具、快照、APK、主题与签名；不要当临时目录清理。恢复还依赖上述固定源码目录。临时构建目录 `/private/tmp/cyt-build` 可单独重建，不是恢复工具的依赖。本维护目录已被 Git 忽略。

当前 APK SHA-256：`daecea6ea06176d8093519e5a4dbae1b5cbd8862e215393f6580699e642c18e4`。

当前主题 SHA-256：`56e3301d26e4064c4f46a52ba4c99c584b5bc447352d5759dbfebf4eaed98074`。

当前深红黑壁纸 SHA-256：`4f235ec7119011e5f69769a98a6a4ed5e384e9686f30ed39ae9f1d3d34574eaf`。此前山景壁纸 SHA-256：`972d5e87a8b9108d0d120386d7779e76bb078594ea996af9cb92c6631277cd03`，保存在原生接管历史备份中。

## 不应再使用的历史入口

- `direct-home-trial/` 是失败的桥接试验档案。其 `home-bridge.apk` 曾与当前完整桌面使用相同包名，不能安装覆盖；`try-direct.py`、`restore-current.py`、`use-direct-home-failed-trial.sh` 不适用于当前状态。
- `full-native-home-trial/` 内复制的三个 `.sh` 是旧文件，保留不适用的相对路径，**不要使用**。只使用固定维护目录 `recovery/` 根部的同名入口。
- `full-native-home-trial/full-native-launcher.apk` 是启动主题修复前版本，当前应使用 `full-native-boot-theme-fix.apk`。
- 不能将当前组件写成 `com.ts.launcher/.MainActivity` 或 `.HomeActivity`；当前完整类名仍在 `com.gathin.tvhome` 命名空间。
- 不要 force-stop 启动器来刷新主题，不要删除原小米桌面、输入法、蓝牙、遥控器、安装或权限组件，也不要批量清理应用。

## 当前主题与已完成修复

当前为静态深红黑渐变；优先应用原生电视横幅，Filmly/夸克使用统一静态封面。动画、高级效果、弹跳、应用及背景光晕关闭。当前原生主题为五列、无额外模块，常用入口为哔哩哔哩、腾讯视频、Filmly、夸克和 YouTube。用户随后明确不要求迁移私有界面数据；实际主题和壁纸仍有备份，旧包数据也未清除。

1. 旧守护在外部 App 内关闭 Home 过滤，导致先回小米。已修改 `CleanHomeController.java`，亮屏且守护启用时持续接 Home；其他按键透传。用户确认单次 Home 和三连正常。该路径仅供恢复旧方案使用。
2. 后来按同型号、同固件的网上实测方案，以项目已有 `-PlauncherApplicationId=com.ts.launcher` 构建**完整桌面本体**。先测试普通启动及回退，再停用旧守护和原 Home，启用原生 Home。没有重新编写桥接入口。
3. 首次原生重启后主题恢复默认。实际文件没有丢失：系统报告存储 mounted 时，应用外置目录仍可能为 null，旧逻辑把它当成主动清空主题。沿上游缓存机制补齐目录就绪判断，增加默认关闭、由当前主题启用的静态壁纸缓存；横幅也读取已有主题缓存。相关文件是 `BootTheme.java`、`Config.java`、`StaticAppBanners.java`、`BootThemeTest.java`。293 项 Java 测试及 lint 通过，随后重启截图与哈希核验主题保留。
4. 远场小爱曾反馈无响应；遥控器语音正常。原厂唤醒开启、麦克风未静音、服务已绑定，原厂设置中关闭再开启后用户表示“应该是可以，刚刚应该是电视没听到我的声音”。保留这一限定，未独立证明所有喊话均识别正常。曾短暂重新启用小米桌面探测兼容性，导致 Home 出现选择器，已立即撤回，最后保持原生模式。

## 待解决：重启时应用晚三四秒出现

目前只读源码检查发现：初次 `onResume → reloadApps` 同步枚举应用，`AppAdapter` 整批准备并替换图标列表，没有逐个异步加载图标或固定三秒延时。现象更像第一次查询或主题添加列表尚不完整，随后包广播或生命周期触发重查。这是推测，尚无首屏枚举日志确认。

下一步应记录首次枚举与后续重查的启动时长、触发原因、`UserManager.isUserUnlocked()`、外置目录状态、Leanback/LAUNCHER 数量、主题应用列表数量及最终图标数量，区分解锁、应用存储就绪、厂商包状态与主题加载问题。当前未增加服务、缓存目录、轮询、延迟或新的 Home 入口。

若以后证实缺少解锁/应用卷就绪通知，可评估复用 `TileRefresh`，单独注册 `USER_UNLOCKED` / `EXTERNAL_APPLICATIONS_AVAILABLE` 的 filter；现有 package filter 带 `package:` scheme，不能直接混加这些无该 URI 的事件。这只能帮助及时重查，不能未经验证承诺消除首屏稀疏。不要先改 Direct Boot 标志或做大型图标缓存。

## 来源与构建记录

- 源码固定基点：`https://github.com/mastermindwdx-coder/cleanyourtv-living`，提交 `b12b44e132c623e95b84f58923873db3654578f6`，本机有未发布的适配修改。
- 同型号同固件完整原生桌面实测：[上游 #1355 的 2026-11-04 反馈](https://github.com/Gathin23/cleanyourtv/issues/1355#issuecomment-6634831784)。
- 现有启动主题缓存来源：[上游 #614](https://github.com/Gathin23/cleanyourtv/pull/614)、[问题 #611](https://github.com/Gathin23/cleanyourtv/issues/611)。当前修复扩展其目录就绪判断及静态壁纸缓存。
- 本地型号配置：`xiaomi-mftr0-os3.0.28-local`；作者其他固件的默认路径未改成通用绕过。
- JDK、SDK、Gradle 缓存暂存在 `/private/tmp/cyt-build`，可能被系统清理；源码构建说明在 `cleanyourtv-living/docs/BUILD.md`。需要重建时先读 `AGENTS.md`、适配指南和构建说明，签名密码从私有文件读取，不回显。
- 本次未提交、推送、创建 PR 或公开发布任何资料。后续操作完成后，在操作日志末尾追加时间、命令、结果、验收及更新后的实际状态。
