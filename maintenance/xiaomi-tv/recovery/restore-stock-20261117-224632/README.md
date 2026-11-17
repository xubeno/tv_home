# 恢复小米桌面与保留自定义桌面

2026-11-17 22:49（北京时间），MiTV-MFTR0 / OS3.0.28.0.UFTMATV。

当前已切回小米系统桌面 `com.mitv.tvhome/.MainActivityUserMode`。自定义完整桌面 `com.ts.launcher` 和旧守护桌面 `com.gathin.tvhome` 均停用，应用和数据保留。当前原厂页面是此前保留的办公模式，未更改原厂界面偏好。

## 以后切回本次自定义完整桌面

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/use-custom-desktop.sh' '192.168.2.120:5555'
```

再次切回小米：

```sh
sh '/Users/beno/Documents/GitHub/Raft_Test/maintenance/xiaomi-tv/recovery/use-xiaomi-desktop.sh' '192.168.2.120:5555'
```

这两个入口调用本目录 `switch-desktop.py`，校验设备和固件，仅切换保留应用的启用状态和系统 Home，不安装、不卸载、不清数据，不启用旧守护。电脑与电视需网络互通且电视 ADB 已开启；IP 变化时替换参数。此前 `restore-previous-desktop.sh` / `enable-living.sh` 针对旧山景守护方案，不是切回本次完整桌面的入口。

## 备份范围

- `before-state.json`：首次恢复前的 Home、角色、无障碍、通知、屏保及停用包状态。
- `launcher-current.apk`：本次从电视实际拉取的完整桌面 APK，643077 字节，SHA-256 `db0c1cd3403626f1c8a3a15dfc8946ee40000a4f37810b362d17c80f906e4299`。
- `theme-config.json` / `theme-wallpaper.jpg`：当前外部主题和深红黑壁纸。
- `theme-wallpapers-cinnamoroll-blue-4k.jpg`：已上传的 4K 玉桂狗图片。
- `backup-manifest.json`：上述文件大小和 SHA-256。
- `retained-custom-desktop.png`：实际切回自定义桌面的画面；原布局、横幅及深红黑壁纸保留。
- `final-xiaomi.png`：动画结束后最终小米原厂办公模式画面。

应用私有偏好（布局、选图及压暗设置）与私有 `static-wallpapers` 图片保留在电视原应用目录，**不是已导出到电脑的全量数据备份**。这次没有卸载、清数据、恢复出厂或重装自定义桌面；以后直接启用原包即可沿用保留的数据。

## 验收与恢复过程

已实际完成“切回自定义 → 再切回小米”，两次核验默认 Home、角色、前台 Activity，结果在 `verified-custom.json` / `verified-stock.json`；截图分别检查通过。最终停留小米桌面。实体遥控器、待机和重启未重测。小爱无障碍成员前后相同；未独立测试语音识别。

初次沿用原完整恢复入口时，已撤销原生接管，但旧守护完整恢复因 `accessibility_enabled` 冲突停止。最早快照没有小爱服务，当前已有小爱，因此不能恢复成全局关闭。保存冲突现场 `installation-before-conflict-resolution.json` 后，`finish-restore.py` 明确保留全局开启和现有小爱成员，仅继续原恢复计划，原始 before/after 快照未改。安装收据最后状态为 restored；旧守护、通知监听、WRITE_SECURE_SETTINGS 与 AppOps 增量已撤销。

直接 `am start` 小米原厂 Home 被 `HOME_STATE` 权限拒绝，因此使用正常系统 Home 按键路径；没有修改权限保护。第一次切换后立即抓图仍含旧动画画面，随后重新抓取最终画面，覆盖 `final-xiaomi.png`。所有恢复资料仅本地保留。
