# CleanYourTV 客厅版：本机试用

> **当前维护入口（2026-11-17）：[维护与恢复说明](../TV-MAINTENANCE.md)。** 当前是完整桌面原生接管 Home，三连 Home 未启用；下方旧段落按历史保留。请只运行本目录根部的恢复脚本，不运行试验目录内复制的同名脚本。完整操作记录见 [会话日志](../SESSION-OPERATIONS-2026-11-16_17.log)。最新未解决项是重启后应用图标晚三四秒补齐。

目标设备：MiTV-MFTR0，Android 14 / OS3.0.28.0.UFTMATV。电视地址仅保存在本地脚本中。

源码：https://github.com/mastermindwdx-coder/cleanyourtv-living

固定提交：`b12b44e132c623e95b84f58923873db3654578f6`。本地为安装助手增加显式精确固件配置，并修复本固件撤销权限后 dumpsys 缺行时的恢复核验：用 DUMP 保护的只读接收器取得 Android 权限 API 的实际结果。作者默认的 3.0.101 路径保持不变。APK 使用优化 Release 构建和本地独立签名。

## 当前配置

2026-11-16 横幅更新：用户要求先看索尼参考截图，暂不改 BRAVIA 布局。本次仅设 uniform_tiles=false，优先使用应用原生电视横幅；Filmly 和夸克使用新绘制的统一风格静态封面，其余缺失横幅的应用使用静态补全。所有封面在应用加载时生成并复用，动画与高级效果继续关闭。旧主题、旧 APK、前后截图和同场景性能记录保存在 `banner-update/`。

- 深色山景静态图片，1920×1080；无视频、无壁纸轮换。
- 关闭动画、高级效果、弹跳、背景光晕和应用光晕。
- 主页放哔哩哔哩、腾讯视频、网易 Filmly、夸克、YouTube；用加号管理快捷入口。
- 约两秒内连按三下实体 Home 可切换小米桌面和新桌面；切换方向之间等待两秒。
- 保留小米原桌面、全部既有应用、原待机方式和原系统屏保设置。
- 不配置个人网络，不安装额外影音客户端；应用 keep_adb=false。用户明确选择暂时保留电视当前 ADB 开启状态，未关闭端口。

## 恢复原桌面

电脑和电视在同一网络，电视已开启 ADB 时运行：

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/restore-xiaomi.sh'
```

按首次快照撤销这次添加的 Home 守护、通知监听、权限与 AppOps，然后停用新桌面，应用数据仍保留。遇到与其他用户改动冲突或固件改变会停止并给出具体项目。完整卸载应先恢复，再执行 `adb -s 192.168.2.120:5555 uninstall com.gathin.tvhome`。

## 再次启用

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/enable-living.sh'
```

脚本后的第一个参数可替换电视地址。若电视上次选择的是小米桌面，模式会保留，再三连 Home 切回即可。

## 验证记录

基础安装构建通过；286 项桌面 Java 测试及 35 项 Python 测试通过。横幅更新后增至 288 项桌面 Java 测试，lint 无错误。基础主题的 40 次模拟左右导航中位帧耗时 10ms，90 分位 12ms，1/40 帧超时；横幅更新复测见 `banner-update/navigation-gfx.txt`。这些是当前静态配置的短时导航测试，不代表全部场景或长期表现。

用户已确认实体遥控器流畅、方向键单步与三连 Home 双向切换通过；设备日志也记录了 mode=stock / mode=clean。完整恢复已实际执行并核对所有快照目标一致，原无障碍为 null / 0，通知监听 null，Home 为小米原桌面；随后已重新启用新桌面。结果见 `validation.json`，恢复证据见 `restore-verification.json`。冷启动、待机唤醒、真实 HDMI 播放未测试，不能据构建或模拟按键认定通过。

签名和安装包保存在本目录，可用于以后同签名升级，请勿公开 `signing.json` 与 `launcher-signing.p12`。本目录及设备快照已被 Git 忽略。固定保存于 maintenance/xiaomi-tv/recovery/，不属于临时构建文件。

壁纸：Daniel Seßler / Unsplash，来源及授权链接见 `theme/wallpaper-source.txt`。图片安装仅用于本机，未公开发布。

## App 内按 Home 闪原桌面修复

2026-11-16：定位为 CleanHomeController 在外部 App 内关闭 Home 按键过滤，原 Home 恢复后约 0.2 秒才由窗口回调切回。改为本地守护启用且亮屏时持续过滤 Home；App 内其他键透传。290 项 Java 测试和 lint 通过；同签名更新后守护 clean/enabled/bound。用户对设置页及 App 内单按 Home、三连 Home 双向切换的合并验收回复“正常了”。旧 APK、修复 APK 与诊断记录在 `home-return-fix/`，现有 `restore-xiaomi.sh`、`enable-living.sh` 保持可用。

## 待机唤醒实测

用户以遥控器电源关闭再开启（不断市电），确认先显示小米桌面再回到新桌面。事件日志核对为待机唤醒：原 Home 先恢复，新桌面进程在待机期间被重建，唤醒后约 3.2 秒完成新桌面显示。自动回归正常，首屏直接新桌面未通过；不计为冷启动或完整重启。代码另有亮屏后 1500ms 恢复探测等待，但不能据此认定它是全部延迟。此次仅诊断并记录，不改电源或待机策略。详见 `home-return-fix/wake-validation.json`。

## 系统直接接管试验

`direct-home-trial/` 保存当前原生 Home 接管试验。独立 Home 入口打开现有桌面，原桌面仅停用，全部配置保留，旧守护暂停。系统 Home 注入路径及实际回退已验证；实体按键、待机唤醒和重启分项见试验记录。`restore-previous-desktop.sh` 回旧守护；`restore-xiaomi.sh` 完整回小米；`enable-living.sh` 启用旧守护；`use-direct-home.sh` 从旧守护切入直接接管。

## 当前日常方案：恢复旧守护

系统直接 Home 试验未通过重启，已撤回并卸载测试入口。当前为试验前山景桌面、原小米 Home 与三连 Home 守护；配置核对一致，守护 clean/enabled/bound。保留用户后来新增的小爱无障碍服务。`restore-previous-desktop.sh` 回本方案；`restore-xiaomi.sh` 完整回小米；`enable-living.sh` 启用本方案。旧直接接管脚本已移入失败试验目录，仅留档。

## 当前日常方案：完整桌面直接 Home（最终）

2026-11-17 完成。当前包 com.ts.launcher，完整组件 com.ts.launcher/com.gathin.tvhome.MainActivity。这是完整桌面本体，没有桥接或本地无障碍 Home 守护。Home、待机和完整系统重启已验证；启动主题读取问题已修复，重启后截图确认山景壁纸和横幅保留。原主题及壁纸文件核验一致。旧桌面数据保留，三连 Home 不启用。

restore-previous-desktop.sh 恢复旧守护和三连 Home；restore-xiaomi.sh 完整恢复小米；enable-living.sh 启用旧守护。均已接入 full-native-home-trial/restore.py，回退已实测。系统重启可能关闭 ADB，手动路径：右上角设置长按 OK → 原生设置 → 账号与安全 → ADB 调试。断电冷启动和长期稳定性未测。
