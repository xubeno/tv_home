# 腾讯与优酷播放历史：本机获取方法

验证日期：2026-12-02（北京时间）。本机为 MiTV-MFTR0 / Android 14 / OS3.0.28.0.UFTMATV；腾讯 TV 包 `com.ktcp.video` / 20.4.0.2013，优酷酷喵包 `com.cibn.tv` / 14.1.1.15。以下记录本次实测路径，客户端版本、登录态或平台接口变化后需要重新核对。

本次已取得腾讯云端历史和优酷客户端历史，并确认腾讯共享日志也能读取。用户已授权使用电视现有会话查询相应平台的历史，**新提取的凭证只在内存使用，只发给对应平台，不新增凭证文件或写入本文**。原始日志可能自带 Cookie，已有私有证据不得公开、整体打包或上传。哔哩哔哩按用户要求暂缓。

## 已验证结果与范围

| 方法 | 2026-12-02 实测结果 | 能证明的范围 |
| --- | --- | --- |
| 腾讯云端历史 API | 320 条；`result.ret=0`、`data.cmd=6`、`data.has_next=false` | 当前账号、当前请求条件下的云端返回；记录时间覆盖 2025-02-10 至 2026-12-01 |
| 腾讯本地共享 `.xlog` | 6 个文件、350 个块成功解压；可提取 5 组最近观看字段快照 | 轮转日志中的缓存记录和事件，不是全量本地数据库；这批日志覆盖 2026-11-29 |
| 优酷客户端历史查询 | 返回并去重得到 77 条；记录时间覆盖 2026-04-24 至 2026-11-29 | 客户端持有的云端缓存与本地记录；未验证一次新的云端全量拉取 |

这些方法尚未接入桌面的“继续观看”或推荐模块；不代表桌面已有历史同步功能。`docs/VIDEO-RECOMMENDATIONS.md` 描述的匿名推荐获取仍按原实现运行。

## 本机文件与准备

下述命令从仓库根目录执行。`TV_SERIAL` 使用当前已授权电视的实际 ADB 地址；本机历史地址及连接办法见 [总维护文档](TV-MAINTENANCE.md)。不要因首次超时就判断 IP 已变，更不要删除 ADB 密钥。

```sh
# 先把 TV_SERIAL 设为当前电视实际的 ADB 地址，再执行：
adb -s "$TV_SERIAL" get-state
HISTORY_DIR='cleanyourtv-living/private/playback-history-20261202'
```

连接必须为 `device`。所有数据、日志、安装包副本和取数脚本都留在被 Git 忽略的 `private/playback-history-20261202/`。这是本次验证目录，复用前检查文件仍存在；不要把整个目录作为公开附件。

## 腾讯：读取本地数据

### 可读的是共享日志，私有数据库仍不可读

本机 ADB 身份为 `shell`。`/data/user/0/com.ktcp.video/databases` 返回 `Permission denied`，`run-as com.ktcp.video` 返回 `package not debuggable`。应用的外部 `Android/data/com.ktcp.video/cache` 和 `files` 也拒绝本次读取。不能将下面的日志读取写成“已经导出了腾讯私有 SQLite 数据库”。

**本机实际可读的共享日志目录：**

```text
/sdcard/ktcp_video/dailylog/video_comktcpvideo/dailylognew/com.ktcp.video/
  log.xlog
  log.1.xlog
  log.2.xlog
  log.3.xlog
  log.4.xlog
  log.5.xlog
```

可以先只读确认目录和文件时间：

```sh
adb -s "$TV_SERIAL" shell ls -l \
  /sdcard/ktcp_video/dailylog/video_comktcpvideo/dailylognew/com.ktcp.video/
```

### 在内存中读取、解压并提取历史字段

使用本机私有脚本 [read_tencent_local_history.py](../../cleanyourtv-living/private/playback-history-20261202/read_tencent_local_history.py)：

```sh
python3 "$HISTORY_DIR/read_tencent_local_history.py" \
  --serial "$TV_SERIAL" \
  --output "$HISTORY_DIR/tencent-local-history.json"
```

脚本通过 `adb exec-out cat <具体日志路径>` 将上述文件读入进程内存，解压后只保存匹配到的历史字段，不保存新的原始日志、解压全文或 Cookie。输出文件权限为 `0600`。如果文件名或格式已变化，应先重新列目录和核对版本，不扩大权限或自动 root。

也支持完全离线复核已有私有日志，不连接电视：

```sh
python3 "$HISTORY_DIR/read_tencent_local_history.py" \
  --log-dir "$HISTORY_DIR/tencent-logs" \
  --output "$HISTORY_DIR/tencent-local-history.json"
```

2026-12-02 已用本次 6 个原始 `.xlog` 离线验证：解压 350 个块、无错误，提取 5 组字段快照。旧 [decode_xlog.py](../../cleanyourtv-living/private/playback-history-20261202/decode_xlog.py) 会把解压全文写入 `.decoded.txt`，仅保留作初次分析依据；后续遵守“新增凭证只在内存”约束时使用上面的内存处理脚本。

### 日志格式与字段含义

本批文件符合旧版 Mars xlog：13 字节块头，负载长度位于头部偏移 5 的小端 32 位整数，块尾为 `0x00`。`0x03` 为未压缩块；`0x04` 使用 raw DEFLATE；`0x05` 先按小端 16 位长度拼接片段，再作 raw DEFLATE 解压。格式依据为 [Tencent/mars 的旧版解析器](https://github.com/Tencent/mars/blob/master/samples/iOS/iOSDemoXlog/PublicComponentV2/decode_mars_log_file.py)，不应假设所有新版本或加密日志都适用。

已验证的记录模式：

```text
[HistoryManager] ... getRecentRecords video=<片名>,time=<位置>,tl=<时长>,ep=<节目更新标签>,score=<评分或空>
```

- `time`、`tl` 对应本批客户端的秒级播放位置与时长；导出为 `position_seconds`、`duration_seconds`。
- `score` 和 `ep` 都可能为空，解析器不能要求评分非空，否则会漏记录。
- `ep` 如“更新至某集”是节目可用集数标签，不能作为实际看到了哪一集的证据。
- 行首时间是日志观察时间，不能直接当作实际观看时间。多次出现可能只是重复读取同一缓存。
- 只提取 `HistoryManager.getRecentRecords` 的缓存条目；`PlayHistory.dealOpenPlayEvent` 表示打开播放流程，若随后 `savePlayHistory.isNeedSaveHistory=false`，不能将它计为已保存的观看历史。

`CloudDataWrapper.historyReqToJson` 中还可能出现 `cid`、`vid`、`strTime`、`viewTime`、`viewTimeMs`，可作进一步诊断线索，但上面的脚本没有把这类请求事件当作新增历史条目。轮转、清理、未记录或被覆盖的历史无法从这批日志补全。

## 腾讯：使用现有登录态查询云端

### 真实端点与请求格式

```text
POST https://tv.aiseet.atianqi.com/v3/video/view_history
Content-Type: application/x-www-form-urlencoded
Cookie: <仅在内存中的现有电视账号会话>
```

安装包 `com.tencent.qqlivetv.model.cloud.f.k()` 确认表单字段为：

| 字段 | 来源／值 |
| --- | --- |
| `reqjson` | 下述 JSON 序列化后的字符串，作为表单值提交 |
| `platform` | `8` |
| `pf` | `qzone` |
| `guid` | 现有电视请求中的对应值，仅内存使用 |
| `oauth_consumer_key` | 现有会话的 `appid` |

本次成功的 `reqjson`：

```json
{
  "cmd": 6,
  "ostype": 8,
  "appVer": "20.4.0.2013",
  "timeStamp": 0,
  "all": 1,
  "page_context": "",
  "scene": 0,
  "support_no_copyright": true
}
```

安装包枚举和分支映射已核对：`cmd=6` 为 `CLOUD_REQUEST_HISTORY_GETALL`；`1/2/3` 分别对应新增、删除、清空，读取时不要试用这些写操作。其他场景、儿童模式与其他版本未作为本轮完成项。

### 会话来源与本机复用

本次从腾讯自身已有私有日志中找到 `/v3/video/view_history` 请求的真实 URL 参数，并在 `loginCookie=` 日志中找到该电视现有账号的 Cookie。成功请求使用的 Cookie 字段名为 `main_login`、`vuserid`、`vusession`、`appid`、`openid`、`access_token`；字段值不进入本文或新凭证文件。

请求 URL 还包含客户端生成的 `Q-UA`、`Q-AS`、`tvskey` 等参数。本次复用了同一电视的已有参数，没有形成适用于其他设备／版本的通用签名生成器，也不能据此假设旧会话长期有效。

已有脚本 [try_tencent_history.py](../../cleanyourtv-living/private/playback-history-20261202/try_tencent_history.py) 读取本次私有目录里现存的 `tencent-logs/*.decoded.txt`，只在内存提取参数和 Cookie，调用固定腾讯主机，并仅导出历史字段和脱敏状态：

```sh
python3 "$HISTORY_DIR/try_tencent_history.py"
```

该脚本不会自动获取新的日志或刷新登录态。已有样本失效时，应在已授权范围内从当前客户端重新确认会话来源并在内存处理；不要另行落盘新的含凭证日志、修改客户端安全配置或伪造账号共享权限。

### 成功判据、字段与失败处理

- 成功需核对 `result.ret == 0`，历史数组为 `data.viewInfo`，并检查 `data.cmd` 和 `data.has_next`。本次 `cmd=6`、320 条、`has_next=false`；不将这个条数视为平台固定上限或无限期全量保证。
- `c_cover_id`、`v_vid` 为节目／视频标识；`c_title`、`v_title`、`c_episode`、`c_ep_num` 保留原值；`v_time`、`v_tl` 为位置／时长字段，`viewTime` 为 Unix 秒级观看时间。保留 `platform` 以便后续区分来源；云端返回不自动等同于仅在本电视上播放。
- 导出采用字段允许清单，排除 Cookie、会话字段及 `dt_reportInfo` 等跟踪数据。
- 直接提交裸 JSON 会返回 `12001 / unexpected end of JSON input`；需要 `reqjson` 表单包装。
- 只有日志 URL 参数而没有账号 Cookie 时，本次返回 `-24 / login status verification failed, AuthStatus[ret:20409]`。补齐现有 Cookie 后成功；该错误不能单独证明账号已退出或令牌已过期。
- 腾讯 `OpenAccountSyncProvider.query_account` 本次返回 `method_ret=-3`，其共享配置不可用；不是取数所必需，也不能修改配置强行开启。私有数据库和未导出的 `TVContentProvider` 被拒绝，不代表云端历史 API 不存在。

## 优酷：读取客户端持有的历史

### 已验证的查询方式

```text
content://com.cibn.tv.provider.YingshiProvider/history_list?count=200&from=home
```

直接由酷喵进程读取自己的历史，不需要从优酷导出登录凭证。远端命令整体传为一个参数，并保留 URI 内的单引号，避免 `&` 被电视 shell 当作后台操作符：

```sh
adb -s "$TV_SERIAL" shell \
  "content query --uri 'content://com.cibn.tv.provider.YingshiProvider/history_list?count=200&from=home'" \
  > "$HISTORY_DIR/youku-provider-raw.txt"
```

必须给出 `count`。本版的根 URI、`/history`、`/lastplay` 查询不匹配实际入口；“No result found” 可能来自被内部捕获的参数／路径异常，不能直接判为没有历史。不要再使用这些失败路径作结论。

### 输出解析与去重

这个 Provider 将每条记录的 JSON 放在 **Cursor 列名** 中，CLI 又会为多行重复打印所有列名，值显示为 `NULL`。本次 77 条记录在原始输出中重复出现 5929 次；`--projection name:...` 不会得到普通的片名列。

解析时对输出中的完整 JSON 对象逐个 `raw_decode`，仅保留有 `videoId` 的对象，再按 `(videoId, episodeVideoId, date)` 去重，按 `date` 倒序排列。示例直接处理上一步文件，不联网：

```sh
python3 - <<'PY'
import json
from pathlib import Path

base = Path('cleanyourtv-living/private/playback-history-20261202')
text = (base / 'youku-provider-raw.txt').read_text(errors='replace')
decoder = json.JSONDecoder()
position = 0
items = {}
while True:
    start = text.find('{', position)
    if start < 0:
        break
    try:
        item, end = decoder.raw_decode(text, start)
    except json.JSONDecodeError:
        position = start + 1
        continue
    position = end
    if isinstance(item, dict) and 'videoId' in item:
        key = (item.get('videoId'), item.get('episodeVideoId'), item.get('date'))
        items[key] = item
records = sorted(items.values(), key=lambda item: item.get('date', 0), reverse=True)
output = base / 'youku-history.json'
output.write_text(json.dumps({
    'source': 'TV Youku cached cloud/local history_list',
    'count': len(records), 'records': records
}, ensure_ascii=False, indent=2) + '\n')
output.chmod(0o600)
print('saved_records:', len(records))
PY
```

常用字段为 `videoName/name`、`episodeName/lastplayFileName`、`episodeVideoId`、`currentPosition/lastplayPosition`、`duration`、`date`；播放位置和时长是毫秒，`date` 是 Unix 毫秒，不能与腾讯秒级字段直接混算。

### 数据来源限制

安装包 `YingshiProvider_.getListCursor()` 优先读 `HistoryCacheDataManager.getHisCacheList()`；缓存为空时合并 `SqlNetLastplayDao` 和 `SqlLastplayDao`，回退查询各取最多 100 项，再受 `count` 限制。它能提供电视当前保存的云端缓存和本地记录，但没有证明所有其他设备上的最新历史已经同步。

安装包中的 `com.youku.history.list.get` 只是已找到的云端接口名；本次未跑通其独立调用，不能将它写成已验证的新鲜云端全量接口。

## 私有证据与收尾

证据均位于 `cleanyourtv-living/private/playback-history-20261202/`：

- [retrieval-result.json](../../cleanyourtv-living/private/playback-history-20261202/retrieval-result.json)：本次取数结论、方法与边界。
- [tencent-history.json](../../cleanyourtv-living/private/playback-history-20261202/tencent-history.json)：320 条腾讯云端记录。
- [tencent-local-history.json](../../cleanyourtv-living/private/playback-history-20261202/tencent-local-history.json)：从本次已有原始日志离线提取的 5 组字段快照。
- [youku-history.json](../../cleanyourtv-living/private/playback-history-20261202/youku-history.json)：77 条优酷客户端记录。
- [export-validation.json](../../cleanyourtv-living/private/playback-history-20261202/export-validation.json)、[after-helper.json](../../cleanyourtv-living/private/playback-history-20261202/after-helper.json)：云端／客户端导出数量、去重、凭证字段检查与设备状态核对。

本次没有安装或更新视频应用、清数据、root 或改变权限。先前诊断用的临时查询 JAR 已从电视删除；以上腾讯日志读取、云端脚本和优酷查询都不需要它。默认 Home、启动次数、无障碍、通知监听、屏保和 ADB 设置与取数前一致。本说明更新只修改本机文件，不重新访问电视或平台接口。
