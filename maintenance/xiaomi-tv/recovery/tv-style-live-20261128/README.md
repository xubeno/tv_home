# 影视资料实时请求与一小时缓存 · 本机试用记录

2026-11-28，MiTV-MFTR0 / Android14 / ARMv7 独立试用包 `com.gathin.tvhome.tvstyle` 已更新为versionCode15 / 3.0-living.3-preview。签名沿用首版试用密钥，不接管小米默认Home。本目录是私人维护材料，包含设备状态、片单、日志和截图，不纳入公开源码。

## 最终行为

- 打开或返回桌面先显示本地片单；距上次请求及成功缓存均满1小时后才在后台请求豆瓣公开资料。
- 最小间隔为3600000毫秒，开始联网前保存请求时间，失败也记一次；进程重开不会绕过。设置的“刷新影视推荐”同样遵守限制，未到时间会提示。
- 同进程只执行一个刷新批次；无后台定时唤醒，离开桌面不启动额外定时任务。超过一小时后下一次进入桌面才检查更新。
- 数据未返回、接口不可用、超时、电影或电视剧列表异常、所需海报失败时保持上次成功片单。成功准备两种列表及所需海报后原子替换JSON。已有有效海报复用，成功后删除已不在片单中的旧海报。
- 最大20条，每类最多10条。单批60秒总期限，连接5秒、读取6秒；仅豆瓣HTTPS接口及图片域名，保持系统TLS校验。图片与资料在工作线程处理，应用列表加载不等待HTTP。
- 影片简介、分类、搜索与应用启动保留。“打开视频应用”依旧是应用入口，不代表影片直达播放。

## 验证与证据

- `build-validation.json`：329项测试，328通过、1项旧界面条件跳过；lint无Error/Fatal，保留142项Warning；公开文件预检398文件通过。
- `standard-build-validation.json` / `standard-manifest.xml`：标准构建无INTERNET权限，旧界面生命周期测试通过。`style-manifest.xml`证明仅显式开启的影视构建合入联网权限。
- `request-validation.json`：原缓存约30分钟，首次打开不请求；随后仅将已备份片单的updated_at临时调旧2小时，测试到期请求。没有改设备时钟、影视条目、账号或系统网络。
- 同一受控到期场景中，电视显示旧20条缓存，实际后台请求成功后更新为新的20条资料；`catalog-before.json` / `catalog-after.json` / `network-log.txt`为对照。新资料是电视真实联网结果，非电脑重新推送。
- `restart-validation.json`：无损重装同一APK让进程重启后，片单保留，进入桌面及手动刷新均未增加请求批次；系统Home仍小米。
- `cached-during-refresh.png`、`home.png`与UI XML是本轮实截。缓存等待、网络失败、必需海报失败、恢复成功及一小时边界由定向JVM测试覆盖；本轮没有关闭电视全局网络模拟断网。
- 实体遥控器、真实HDMI、完整电视重启、长期稳定及实际电影播放未验收。

## 文件与维护

最终包 `living-home-live-preview.apk` 约669 KiB，精确字节数、SHA-256与v2/v3签名见 `apk.json`。新资料仍存试用包外部私有目录 `film_catalog.json` / `recommendations/`；请求时间存应用内部 `film_catalog_sync` 偏好。不要清除偏好来加速常规刷新，也不要force-stop启动器。

打开试用版：

```sh
adb -s 192.168.2.120:5555 shell am start -n com.gathin.tvhome.tvstyle/com.gathin.tvhome.MainActivity
```

源码参数 `-PtvStyleHome=true -PlauncherApplicationId=com.gathin.tvhome.tvstyle`。未开启影视模式的标准构建保持离线；无需Google服务或电脑常在线。旧的Python刷新脚本仍可用于离线导入，日常不再需要。前版APK与资料备份在相邻 `tv-style-media-20261128/`；较低版本不保证无损降级，不自动卸载、清数据或改原桌面。
