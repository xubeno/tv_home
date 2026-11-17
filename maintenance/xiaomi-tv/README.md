# 小米电视固定维护资料

这是长期保留的维护目录，包含说明、操作日志、恢复工具和必要快照。请勿当临时文件清理。

- [维护与恢复说明](TV-MAINTENANCE.md)：后续会话先读这里，含当前状态和完整操作命令。
- [详细操作日志](SESSION-OPERATIONS-2026-11-16_17.log)：保留历史操作，末尾记录本次目录迁移。
- [恢复旧方案及三连 Home](recovery/restore-previous-desktop.sh)
- [恢复小米原桌面](recovery/restore-xiaomi.sh)
- [完全恢复小米后再次启用旧方案](recovery/enable-living.sh)
- [迁移文件校验清单](MIGRATION-2026-11-17.json)

恢复所需脚本、安装快照、APK、壁纸和签名均已完整迁入 `recovery/`；脚本仍依赖项目下的 `cleanyourtv-living/custom-tools/` 源码。旧的 `tv-launcher-backup/` 目录已移除，请使用上述新入口。

**当前状态（2026-11-17 22:49）：已恢复小米默认桌面**。完整自定义桌面 `com.ts.launcher` 与旧桌面均停用并保留数据。已实测切回完整自定义桌面，再切回小米成功。APK、主题、壁纸和状态备份见 [本次恢复记录](recovery/restore-stock-20261117-224632/README.md)。

- [以后切回本次完整自定义桌面](recovery/use-custom-desktop.sh)
- [再次切回小米桌面](recovery/use-xiaomi-desktop.sh)

下列旧守护入口及维护说明中的早期试验按历史保留；不要将旧山景守护方案当作本次完整自定义桌面。

本目录包含本机私有日志、快照和签名，已被 Git 忽略，仅供本地维护。
