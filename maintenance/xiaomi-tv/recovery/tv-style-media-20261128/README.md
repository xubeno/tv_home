# 客厅桌面影视版 · 本机试用记录

2026-11-28，在 MiTV-MFTR0 / Android 14 / ARMv7 上，将独立包 `com.gathin.tvhome.tvstyle` 更新为 versionCode13 / 3.0-living.2-preview。原小米 Home、角色及旧桌面停用状态不变，退出时电视停留在新影视首页。本目录含影视缓存、个人设备信息与截图，不进入源码公开范围。

## 使用

```sh
adb -s 192.168.2.120:5555 shell am start -n com.gathin.tvhome.tvstyle/com.gathin.tvhome.MainActivity
```

首页：精选大图 → 类型按钮 → 电影推荐 → 电视剧推荐 → 收藏应用。上下方向键进入栏目，左右选择海报，确认看简介；返回关闭详情。搜索支持当前片单的标题、演职员及类型，也支持本机应用名称或包名。应用页保留六列应用网格。

“打开视频应用”仅打开已安装的视频应用入口，目前识别到网易爆米花、云视听极光、云视听小电视与YouTube。需要在应用内搜索片名；没有实现影片直达、会员同步或直接播放。无Google服务依赖，无账号、个性化或观看历史。

## 资料与刷新

`catalog/film_catalog.json` 保存20条电影／电视剧资料，`catalog/recommendations/` 保存20张海报及4张横幅，共25个文件。来自豆瓣公开列表、单片详情与剧照接口，页面显示来源及日期。资料为2026-11-28的本地快照，未做电视端自动刷新；断网可浏览、筛选及搜索已导入的缓存。片单顺序沿用取得的公开推荐列表，非个性化排序。

重新生成（需要联网，失败时保留原片单JSON）：

```sh
python3 cleanyourtv-living/custom-tools/refresh_recommendations.py --output maintenance/xiaomi-tv/recovery/tv-style-media-20261128/catalog --count 10
```

导入时先推送图片、最后写入JSON，走既有受权限保护的ThemeProvider；不要写入旧包名的目录。示例Python（从仓库根目录运行）：

```python
from pathlib import Path
import subprocess
cache = Path('maintenance/xiaomi-tv/recovery/tv-style-media-20261128/catalog')
base = ['adb', '-s', '192.168.2.120:5555']
subprocess.run(base + ['shell', 'mkdir', '-p', '/data/local/tmp/living-media/recommendations'], check=True)
paths = sorted((cache / 'recommendations').glob('*.jpg')) + [cache / 'film_catalog.json']
for file in paths:
    relative = file.relative_to(cache).as_posix()
    remote = '/data/local/tmp/living-media/' + relative
    subprocess.run(base + ['push', str(file), remote], check=True)
    uri = 'content://com.gathin.tvhome.tvstyle.theme/' + relative
    subprocess.run(base + ['shell', 'content write --uri ' + uri + ' < ' + remote], check=True)
subprocess.run(base + ['shell', 'am', 'start', '-W', '--activity-clear-task', '-n',
                       'com.gathin.tvhome.tvstyle/com.gathin.tvhome.MainActivity'], check=True)
```

脚本生成的路径限定数字影片ID，不能替换成任意外部输入。缓存文件不放入公开源码或发布包。数据接口没有可用性保证。

## 验证与文件

- `apk.json`：签名、精确字节数及SHA-256；已检查v2/v3签名，约661 KiB。
- `build-validation.json`：321项测试，320通过，1项旧布局条件跳过；lint无Error/Fatal；源码允许清单检查395文件通过。
- `interactions.json`：实机简介、类型筛选、电视剧栏目、DB片名搜索均通过。`genre-ui.xml`与`film-search-ui.xml`为对应界面证据。
- `final-state.json`：最终更新后方向键下+确认打开简介、视频应用选择器、Home返回小米、默认Home/角色及旧桌面状态检查均通过。
- `home.png`是最终APK首屏实截；`detail.png`、`series.png`、`genre.png`、`search.png`是本轮电视界面截图。ADB模拟操作不能代替实体遥控器验收；真实HDMI、重启、长期稳定及实际电影播放未验证。

## 构建与回退

构建参数 `-PtvStyleHome=true -PlauncherApplicationId=com.gathin.tvhome.tvstyle`；标准构建不开启此界面。使用首版目录中的本地预览签名，仅可更新这个独立试用包，不可用于旧 `com.gathin.tvhome` 或Google包。

本版没有更改默认桌面，按Home系统目标仍是小米。若用户决定撤掉试用版，可只卸载 `com.gathin.tvhome.tvstyle`，但会丢失试用版自己的偏好与壁纸；该命令本轮未执行。首版APK保留在相邻 `tv-style-preview-20261128/`，因版本号较低，不保证无损降级；不要为回退自动卸载或覆盖原桌面。
