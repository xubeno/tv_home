# 完整桌面直接 Home 试验

仅本机 MiTV-MFTR0 / OS3.0.28.0.UFTMATV / Android 14。

来源：https://github.com/Gathin23/cleanyourtv/issues/1355#issuecomment-6634831784

使用原项目已提供的 `-PlauncherApplicationId=com.ts.launcher` 构建完整桌面。实际 Home 是 `com.ts.launcher/com.gathin.tvhome.MainActivity`，该进程自己绘制桌面，不转跳其他包，没有桥接 Activity。构建保留现有本地横幅能力，290 项测试、lint 和签名验证通过。

用户随后明确表示不必保留数据，因此不添加或安装界面数据迁移接口；仍保留旧包全部数据、原 APK 与本次备份。已将实际 `config.json` 和 `wallpaper.jpg` 复制到新包，逐字节核对一致；电视端私有的每行图标数量及应用选择等使用新安装默认值。

新包先作为普通应用通过 8 秒前台检查，再停用旧守护、原小米桌面与旧本地桌面（全部保留数据），系统解析、注入 Home 和任务类型核验均为完整新桌面。

## 恢复

- `../restore-previous-desktop.sh`：恢复小米系统 Home、之前的本地桌面和三连 Home 守护，旧数据不变。
- `../restore-xiaomi.sh`：完整恢复小米桌面，原来的完整恢复流程仍保留。
- `../enable-living.sh`：启用旧守护方案，先退出本次原生接管。

恢复脚本 `restore.py` 在接管前已实际执行通过。顺序是先启用小米 Home，再停用新包、重新启用旧包、恢复旧守护和自身无障碍成员，保留其他无障碍服务。脚本校验设备身份与固件；重启若关闭 ADB，需要在电视账号与安全重新打开。

## 验收

实体 Home、待机唤醒和系统重启分项在 validation.json 记录；未通过前不称最终成功。三连 Home 在原生接管下不启用，恢复旧方案后可用。断电冷启动未验证。

## 启动主题修复

首次完整系统重启的 Home 接管成功，但 UI 回到默认。主题 JSON 和壁纸内容与备份逐字节一致；启动日志确认系统已报 MEDIA_MOUNTED 时 getExternalFilesDir 仍返回 null。沿上游 #614 的已有缓存方案补齐应用目录就绪判断，避免误删缓存和清空电视端选择，并以 early_boot_theme_cache=true 缓存当前静态壁纸，静态封面也读取启动缓存。293 项测试、lint 通过，同签名更新后已预热，最后一轮重启验证进行中。

远场唤醒曾反馈无响应，遥控器语音正常；原厂唤醒开关开启、麦克风未静音、原厂服务已绑定。经原厂开关关闭再开启后，用户表示应该可用，先前可能未听到其声音。最终重启一并确认。

## 最终核验

系统启动时长约 174 秒、boot_count=578，日志确认已完整重启。Home 与角色均为 com.ts.launcher，截图和文件哈希核验主题及壁纸保留。293 项测试及 lint 通过。遥控器语音可用，远场开关开启、麦克风未静音，用户表示应该可以，先前可能没听清；未夸大为独立识别验证。原厂小爱无障碍保留。详细状态见 final-verification.json。
