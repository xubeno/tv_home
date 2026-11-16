# 系统 Home 直接接管试验

仅本机 MiTV-MFTR0 / OS3.0.28.0.UFTMATV / Android 14。

本地构建的 `com.ts.launcher/.HomeActivity` 是 8.5KB 无权限 Home 入口，在 onResume 中通过显式组件打开现有 `com.gathin.tvhome/.MainActivity`。现有桌面 APK、数据、主题与壁纸都不迁移。此试验根据上游其他固件的包名相关接管经验验证，不声称反编译确认了本机内部白名单。

实际结果：原桌面启用时设置默认 Home 后仍不直接选中；仅暂时停用 `com.mitv.tvhome`、保留它的数据后，系统 HOME 解析为 `com.ts.launcher/.HomeActivity`。暂停原 Home 守护并移除其无障碍成员后，从设置页注入 Home 可直接到现有桌面，配置 JSON 对照一致。三连 Home 暂不提供。

## 恢复入口

- `../restore-previous-desktop.sh`：恢复试验前的小米系统 Home、新桌面守护、无障碍成员及三连切换。已实际执行，Home 解析原桌面、守护 clean/enabled/bound，随后重新启用直接接管。
- `../restore-xiaomi.sh`：先撤销直接接管，再运行原完整恢复并停用新桌面，数据保留。
- `../enable-living.sh`：原来的守护方案启用入口，已接入直接试验回退。
- `../use-direct-home.sh`：从旧守护方案切入系统直接接管；固定本机地址，脚本验证设备身份。失败自动恢复旧方案。

需要 ADB 在线。调试若被系统重启关闭，先在电视设置的账号与安全重新开启，不清除 ADB 密钥。

紧急恢复原系统 Home（仅当此试验已启用时）：先 `adb -s TV shell pm enable --user 0 com.mitv.tvhome`，再 `adb -s TV shell pm disable-user --user 0 com.ts.launcher`，之后运行恢复脚本补齐旧守护。

## 本地证据

`before.json` 是试验开始前状态；`launcher-before.apk` 为从电视拉取的已安装 APK；`config-before.json` 为从电视读取的真实配置；`trial.json` 为逐步结果；`restore-verification.json` 为实际回退核验。所有文件仅本地保留，不公开。

用户确认实体 Home 和 App 内 Home 正常、待机能回到新桌面；仍见一瞬间不明闪现。事件记录显示唤醒后旧短视频 App 先恢复，随后是 Home 入口和现有桌面，原小米桌面未恢复；不计为零闪现。系统重启正在验收，断电冷启动未验证。

## 最终状态：已撤回失败试验

系统重启后 Home 入口显示无法打开原桌面的错误页，验证失败，未作为日常方案交付。用户重新开启 ADB 后，已运行恢复脚本，确认系统 Home 恢复小米、守护 clean/enabled/bound、WRITE_SECURE_SETTINGS 仍授予、通知监听保留、电视配置 JSON 与试验前完全一致；保留系统重启后新增的小爱无障碍成员。失败入口 `com.ts.launcher` 已卸载，试验 APK 与源码仅供本地留档。用户实体复验三连 Home 双向切换，反馈“正常”。

根目录已不再提供 `use-direct-home.sh`，旧试验入口已归档，勿运行失败试验。`restore-previous-desktop.sh`、`restore-xiaomi.sh` 和 `enable-living.sh` 保留。
