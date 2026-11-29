# 桌面视频推荐：接口、过滤与维护

本文件是本功能的维护入口。需求确认于 2026-11-29：只抓已安装的腾讯视频／云视听极光、优酷／酷喵、哔哩哔哩／云视听小电视、芒果TV；过滤电视端不可用内容；重复内容按 **腾讯 > 优酷 > B站 > 芒果TV** 保留。仅调整推荐区的数据与影片打开行为，保留其他页面、图标、收藏、壁纸和系统 Home。

## 当前行为

1. 通过 PackageManager 检查已安装、启用且有启动入口的四个精确 TV 包名。不扫描账号，不安装平台，不把手机端同品牌应用当成电视客户端。
2. 后台获取对应平台公开列表，并检查电视片库或已验证的电视片目标识；未知可用性的条目不进入展示。
3. 按电影／剧集与视频展示，卡片标注来源平台。详情的按钮打开该平台内的对应影片，不再弹出泛用视频应用选择器或要求用户重新搜索。
4. 内容通过检查后才去重。缓存保留去重前各平台的可用版本；卸载或停用高优先级平台后，重新读取缓存可显示低优先级且仍安装的平台版本。
5. 只有影视试用构建合入联网权限与平台查询。标准离线桌面的权限、入口和图标路径保留。

## 平台接口与电视入口

| 平台 | 精确 TV 包名 | 公开列表 | 电视可用性检查 |
| --- | --- | --- | --- |
| 腾讯 | `com.ktcp.video` | 官网首页 getPage JSON | 电视搜索结果必须匹配同一 CID、片名及平台内正片入口 |
| 优酷 | `com.cibn.tv` | 官网 webhome 初始数据 | 暂仅保留指定客户端版本下实机核对过的片目，其他未知项排除 |
| B站 | `com.xiaodianshi.tv.yst` | 公开热门视频、番剧／国创榜单 | UGC 查询电视详情；PGC 暂仅保留指定版本下实机核对过的季 |
| 芒果 | `com.hunantv.license` | 客户端声明的 OTT 专用片库 | 只接受 OTT 正片条目及有效 clipId、playPartId，排除预约和外跳 |

这些是当前实测可调用的第一方站点／客户端内部接口，平台没有对本项目提供长期稳定性承诺。公开热门／榜单不等于电视账号个性化推荐。会员影片可进入原生详情／试看；是否完整播放仍由原客户端、账号及版权决定，本功能不替代或绕过鉴权。

### 腾讯

```
POST https://pbaccess.video.qq.com/trpc.vector_layout.page_view.PageService/getPage?video_appid=3000010&vversion_platform=2
```

JSON 请求体由 `PlatformRecommendations.tencentBody()` 构造，来自官网首页预取格式。page_type=channel、page_id=100101、scene=channel，匿名默认参数，不携带 Cookie、设备 GUID 或账号。读取 data.CardList，跳过 ad_list，只接受合法 CID、有片名及已上线状态的节目卡片；不使用 cut_vid 预告片 ID。

```
GET https://tv6.aiseet.atianqi.com/i-tvbin/qtv_video/search/get_search_all_type
    ?format=json&page_size=10&page_num=0&tv_cgi_ver=2.1
    &Q-UA={公开客户端产品及版本参数}&key={URL编码片名}
```

注意可用主机是 `tv6.aiseet.atianqi.com`。本轮普通 tv 主机返回空响应。Q-UA 只含 QV=1、PR=VIDEO、PT=SNMAPP、VN=20.4.0、VN_CODE=1278008，不伪造设备身份，不使用用户令牌。响应 result.ret、result.code 均须为 0。匹配 cell_type=0、outside_type=0、cell_info.id=CID、actionId=1、actionArgs.cover_id.strVal=CID，且标题规范化后相同。只匹配标题或搜索结果位置不够。

```
tenvideo2://tvrecommendation/video?action=1&cover_id={cid}
```

通过 ACTION_VIEW 指定腾讯 TV 包。2026-11-29 已核对多喜一家人、八仙！、遮天、现在就出发 第4季；后者由用户直接确认电视片名，未计为截图通过。

### 优酷

```
GET https://www.youku.com/ku/webhome
```

读取 window.__INITIAL_DATA__ 的 moduleList/components/itemList，只接受 JUMP_TO_SHOW。action_value 为节目 show_id，img/hImg 为海报／横图。页面含裸 undefined，解析器使用不递归的逐字符扫描，仅将不在字符串中的该词转换为 null，在根对象结束时停止，不运行后续网页 JavaScript；覆盖20万字符字段回归，避免长字符串导致正则栈溢出。跳过预约节目。

```
cibntv_yingshi://yingshi_youku_detail?id={show_id}
```

show_id 使用网页节目字符串 ID，不能替换为卡片数字 ID、预告片 videoId 或 showId 参数。

**当前限制：尚未跑通能批量确认所有网页影片 TV 可用性的匿名接口。** 官网片单本身不能当成 TV 版权证明。已正常尝试客户端详情网关；匿名响应、资源标识与权限条件尚未形成可用的通用检查。因此当前只放行酷喵 14.0.1.15 实机核对过的四个 ID，且要求本次公开片单仍含同名同 ID：嫁金钗、欢迎来龙餐馆、光阴之外、十万狂花入梦来。更换客户端版本或新片均先过滤。

这不是完整自动覆盖；实机记录也不能实时发现后续版权变更。改进时应替换 `TvContentEligibility` 的保守登记，而非无条件放开网页片单。不要引入私人设备签名、伪造认证或复制账号凭据。

### B站

```
GET https://api.bilibili.com/x/web-interface/popular?pn=1&ps=20
GET https://api.bilibili.com/pgc/web/rank/list?day=3&season_type=1
GET https://api.bilibili.com/pgc/web/rank/list?day=3&season_type=4
GET https://api.bilibili.com/x/tv/ugc/view?aid={aid}
```

UGC 热门取 aid、title、pic、owner；aid 保留为字符串／64位，不转成32位整数。电视详情必须 code=0、aid 与标题相符、state=0。-689、-404、缺少字段、超时或其他未知状态均排除；显式拒绝后不会把旧条目补回来。本轮《狗熊岭决战》返回播控鉴权失败，已作为负向回归样例。

```
# UP 主视频
yst://com.xiaodianshi.tv.yst?type=3&isBangumi=0&avId={aid}
# 番剧／国创
yst://com.xiaodianshi.tv.yst?type=3&isBangumi=1&seasonId={season_id}
```

UGC 的 season_id 是 UP 主合集时，不可用作 PGC seasonId。PGC 的通用匿名电视详情检查尚未跑通，当前仅放行小电视 1.8.9 下实机核对的灵笼 第二季（46585）、凡人修仙传（28747），并要求仍出现在本次榜单且同名。其他季排除，不用网页可见性推断 TV 版权。季级入口的分集与续播由客户端决定，精确分 P／指定分集并未作为已完成能力。

### 芒果TV

```
GET https://pianku.api.mgtv.com/rider/list/ott?platform=ott&pn=1&pc=30&sort=c2
```

客户端代码声明的路径是 `rider/list/ott`，**没有 /v3 后缀**。与早期评估的 pcweb/v3 不同，正式接入采用 OTT 专用片库。该 OTT 路径不采用网页的 channelId 分组，实测附加不同 channelId 会返回相同混合列表；按实际 fstlvlId（3电影、2剧集、1综艺、50动漫等）归类，从30条候选中轮流选择不同类型，最多12条。按 clipId 去重。要求 code=200、contentType=0、jumpKind=0、有效 clipId 和非零 playPartId；排除明确预约／尚未上映信息。sort=c2 的完整排序含义与首页个性化顺序未验证。

```
mgtvapp://vod/player?clipId={clipId}&partId={playPartId}&fullPlay=0
```

使用 TV 的 mgtvapp scheme，不使用手机 imgotv 链接。partId 来自当前 OTT 列表，属于具体分集；fullPlay=0 在本机进入原生详情与选集，可能自动显示预览／广告／试看。已核对今天是太阳雨、八仙！、后会友期、小巷人家。

## 简介补全与缓存升级（19 / 3.0-living.6.1-preview）

推荐列表不一定包含完整简介。此前直接使用列表字段，造成腾讯简介为空、芒果OTT的story为空、B站番剧未填介绍，详情面板大量显示“暂无剧情简介”。现改为在电视可用性检查之后，向同一平台的详情接口补抓正文：

| 来源 | 接口 | 正文字段与核对 |
| --- | --- | --- |
| 腾讯 | `https://node.video.qq.com/x/api/float_vinfo2?cid={cid}` | c.description，核对返回片名与当前CID对应卡片的片名 |
| B站番剧／国创 | `https://api.bilibili.com/pgc/view/web/season?season_id={season_id}` | result.evaluate，核对season_id与title／season_title |
| 芒果 | `https://pcweb.api.mgtv.com/video/info?vid={playPartId}` | data.info.detail.story，核对clipId和节目名；不把短desc当成长简介 |
| 优酷、B站UP主视频 | 保留现有列表／电视详情来源 | 优酷desc、B站电视详情desc；已有正文不重复请求 |

补抓仅用于文字资料，不作为电视版权证明，不改变已安装平台检查、电视过滤或去重优先级。没有恢复豆瓣或增加账号凭据。

简介与图片在最多3个后台工作线程中处理；简介请求共享20秒预算，仍受整轮90秒限制。接口失败不会删除已通过电视检查的卡片，也不会清空同平台、同内容ID、同片名的旧简介。正文最多600字符；平台确实没有返回正文时才使用原空态，不能用广告短句或其他影片的内容冒充。

新缓存增加metadata_revision=1。旧版简介缓存会在升级后自动触发一次刷新，不必等满原一小时间隔；开始请求时持久化本次修订号，后续继续遵守原节流规则。详情面板布局、按钮及外部影片跳转均不变。

本轮修复验收结果在文末追加；此前18版接入记录作为历史证据保留。

## 去重规则

- 在可用性检查之后按腾讯、优酷、B站、芒果的顺序处理，保留第一个可用版本。
- 标题经 Unicode NFKC、大小写统一、空白和标点清理后比较。八仙！与八仙! 可合并。
- 保留完整季数／版本名称，不做模糊子串匹配。第1季与第2季、正片与带花絮标题的视频不会因为部分同名就合并。
- 电影和其他视频分类分别比较；两个来源均有可靠年份且年份不同则保留，不把明确不同年份的同名作品合并。当前来源未必都给年份，未知年份的同名作品仍有误合并边界；完善元数据后应优先补充年份／制作版本标识。
- 高优先级版本被电视接口拒绝时不占据去重键；低优先级版本可继续显示。缓存中的未安装平台先移除，再执行去重。

## 缓存、线程与升级清理

新缓存 `platform_recommendations.json` 使用 schema=2，保存去重前各平台的已检查候选；海报在 `platform_artwork/`，ID 含平台命名空间。schema=1 不读取、不迁移内容、不作为失败回退。

启动／返回先异步读取缓存，再后台刷新。相同安装状态下最短请求间隔一小时，并跨进程保存尝试时间；安装、卸载、停用、版本变化可触发新的平台集合刷新。腾讯检查整个至多30条的首页候选池，避免较晚出现的重复影片错用低优先级平台；其他平台最多12条（优酷当前4条），原始候选最多80条；缓存有效期最长24小时，超期先隐藏。平台接口故障仅可保留该已安装平台仍有效的旧记录，不延长旧检查时间；明确拒绝的条目不回流。全部来源失败且平台集合未变时，保留原 JSON 字节。

四个平台并行，元数据阶段最多45秒、整轮最多90秒；连接5秒、读取6秒。图片最多三个并行请求，单张5 MiB，尺寸上限12000；接受能解码的 JPEG/PNG/WebP，不依赖文件名判断内容。每个平台为首个电影和首个其他视频各缓存一张横图，最多两张，其余大图回用海报，限制电视堆内存。图片准备完才原子提交 JSON，失败图片只影响对应卡片，旧缓存不会出现写到一半的 JSON。

图片仅允许已列出的第一方 CDN HTTPS 主机，重定向重新验证白名单、端口和用户信息；保持系统 TLS 校验。无账号 Cookie、电视设备认证、观看记录同步或个人推荐身份。

升级时删除旧 `film_catalog.json`（含 AtomicFile 辅助文件）、`recommendations/` 图片及旧 `film_catalog_sync` 偏好。旧抓取脚本、评分展示、豆瓣域名请求和旧主题导入路径均移除。只清理这一模块；不删 config.json、wallpapers、收藏、应用或其他桌面包。维护前的私人备份不参与运行时回退。

## 源码位置与扩展步骤

| 文件 | 职责 |
| --- | --- |
| `RecommendationPlatform.java` | 平台优先级、精确包名、安装检查、受限深链构造 |
| `PlatformRecommendations.java` | 各来源解析、电视检查、统一候选字段 |
| `TvContentEligibility.java` | 尚无通用检查时的保守实机登记和版本限制 |
| `RecommendationHttp.java` | HTTPS、请求方法、来源头、白名单、大小与期限 |
| `FilmCatalogRepository.java` | 刷新节流、并行、缓存失败隔离、图片与原子提交 |
| `FilmCatalog.java` | schema校验、安装／过期过滤、去重、解码、旧数据清理 |
| `FilmPanels.java` | 推荐卡片、来源与原生详情；布局沿用原推荐区 |
| `TvStyleActivity.java` | 生命周期刷新、缓存展示、按内容打开平台 |

新增平台时：先独立验证公开列表、电视可用性正反例、精确深链；再增加 enum、试用 manifest 的 package query、HTTP白名单、解析／检查适配和回归。未知状态必须排除；不能仅因网页HTTP200或 am start 成功就放行。调整优先级只改 enum 顺序并更新去重测试。本文件应与实现和实际验证状态同时更新。

## 验证与已知边界

单元回归覆盖仅安装平台发请求、卸载后的去重候补、四平台顺序、标点／季／年份、非法缓存／跳转、PNG图片、请求中缓存原子性、断网保持、B站负向条目不回流、腾讯平台外结果拒绝、优酷裸 undefined、大字段与版本限制、节流及旧导入路径拒绝。

构建命令（使用自己的 JDK／SDK／Gradle 缓存，不硬编码维护者路径）：

```
sh launcher/gradlew -p launcher --offline --no-daemon -PtvStyleHome=true \
  -PlauncherApplicationId=com.gathin.tvhome.tvstyle \
  testReleaseUnitTest lintRelease assembleRelease
python scripts/check_public.py
```

实机接入后的条数、安装／签名、配置对照与影片打开验收结果在完成后追加到下节。自动测试不能替代实体遥控器、完整播放、冷启动或长期接口稳定性验证。各平台内广告与会员规则仍由原客户端处理。

### 本轮接入验收

已在本轮连接的 Android 14 电视完成同签名无损更新：独立包 `com.gathin.tvhome.tvstyle`，版本 **18 / 3.0-living.6-preview**。未卸载或清除桌面数据，原桌面与平台客户端保留。

| 平台 | 电视实际缓存候选 | 去重后显示 |
| --- | ---: | ---: |
| 腾讯 | 25 | 25 |
| 优酷 | 4 | 3 |
| B站 | 10 | 10 |
| 芒果 | 12 | 11 |
| 合计 | 51 | 49 |

这是本轮瞬时片单，不是固定条数。电视自行联网抓取，未把电脑抓取结果导入来冒充电视刷新。重复的《欢迎来龙餐馆》（腾讯／优酷）和《古乐风华录》（腾讯／芒果）均保留腾讯版本。B站负向样例未进入新缓存。

| 从桌面卡片打开 | 本轮原生证据 | 结果 |
| --- | --- | --- |
| 腾讯《四渡》 | 原生详情片名、正片条目与截图 | 对应影片通过 |
| 优酷《光阴之外》 | 控制层明确显示“光阴之外 第1集” | 对应影片通过 |
| B站《灵笼 第二季》 | 原生 UI 选中“灵笼 第二季-第1话” | 对应节目通过；截图为空，不计截图通过 |
| 芒果《八仙！》 | 原生详情片名、正片／试看条目和截图 | 对应影片通过 |

这些操作均由桌面的详情按钮进入相应客户端，未用泛用应用选择器代替影片跳转。通过ADB方向键检查卡片导航；没有新增账号登录、会员购买或改客户端设置。原客户端正常使用时可能记录观看进度。本轮未做完整影片、付费权益、实体遥控器、冷启动或长期稳定性验收。

核对结果：旧 `film_catalog.json` 和 `recommendations/` 已从电视应用目录删除；新片单返回桌面后逐字节相同。主题 config.json 前后逐字节一致。默认Home、无障碍、通知监听、屏保和包停用状态均与更新前一致。应用分页18张卡片内部（含收藏星标）与此前确认的截图逐像素相同，未重做旧图标。

影视试用构建343项测试：342通过、1项旧界面条件跳过，包含显式开启的真实接口检查。标准离线构建343项测试：341通过、2项条件跳过；其APK仍不含INTERNET权限。两构建lint均无Error/Fatal。签名试用APK约764.6 KiB，低于本仓库768 KiB预算；公开允许清单405文件检查通过。没有提交、推送或发布。

原APK、配置快照、原始UI XML／截图、像素对照、两种构建结果及 `validation.json` 留在本机受忽略的 `private/platform-integration-20261129/`。维护文档不携带电视地址、用户账号、签名私钥或个人截图。当前优酷及B站番剧仍遵守上文的保守登记边界，不把本轮成功表述为全部新片自动覆盖。


### 简介修复验收（2026-11-29）

已同签名覆盖更新至 **19 / 3.0-living.6.1-preview**。电视在首次打开时自行把旧缓存补刷为metadata_revision=1，没有手工导入简介，也没有清空收藏或主题。

本轮电视取得52个可用候选，腾讯26／26、优酷4／4、B站10／10、芒果12／12均有正文；去重后仍显示49个节目。对照修复前，腾讯0／25、芒果0／12、B站番剧缺2条；问题来自缺少平台详情补抓，而非面板隐藏了已有文字。

直接在桌面打开以下简介面板，UI XML正文与本机缓存匹配，且不再出现暂无剧情简介：腾讯《欢迎来龙餐馆》71字符、芒果《今天是太阳雨》77字符、B站《灵笼 第二季》130字符、优酷《光阴之外》原有10字符简介保留。本轮只核对简介，未通过打开影片按钮产生新的播放操作。

346项回归中345通过、1项旧界面条件跳过，包含真实平台接口检查；lint无Error/Fatal。回归新增正文路径、节目ID／片名不匹配拒绝、简介接口故障保留旧正文，以及详情面板实际显示介绍而非空态。公开允许清单405文件检查通过。同签名APK约764.6 KiB，仍在原预算内。

主题config.json与系统Home／无障碍／通知监听／屏保／包停用状态保持不变；应用页18张卡片内部与18版截图逐像素一致，收藏星标保留。实机UI、缓存覆盖率和完整性证据仅存本机 `private/overview-fix-20261129/`，不进入公开源码包。
