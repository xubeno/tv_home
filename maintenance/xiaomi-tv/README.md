# 小米电视固定维护资料

这是长期保留的维护目录，包含说明、操作日志、恢复工具和必要快照。请勿当临时文件清理。

- [维护与恢复说明](TV-MAINTENANCE.md)：后续会话先读这里，含当前状态和完整操作命令。
- [详细操作日志](SESSION-OPERATIONS-2026-11-16_17.log)：保留历史操作，末尾记录本次目录迁移。
- [恢复旧方案及三连 Home](recovery/restore-previous-desktop.sh)
- [恢复小米原桌面](recovery/restore-xiaomi.sh)
- [完全恢复小米后再次启用旧方案](recovery/enable-living.sh)
- [迁移文件校验清单](MIGRATION-2026-11-17.json)

恢复所需脚本、安装快照、APK、壁纸和签名均已完整迁入 `recovery/`；脚本仍依赖项目下的 `cleanyourtv-living/custom-tools/` 源码。旧的 `tv-launcher-backup/` 目录已移除，请使用上述新入口。

当前电视仍是完整桌面 `com.ts.launcher` 原生接管 Home，三连 Home 当前关闭。未解决的开机图标延迟、未测项目及历史失败入口均见维护说明。此次迁移没有执行电视恢复或改动电视配置。

本目录包含本机私有日志、快照和签名，已被 Git 忽略，仅供本地维护。
