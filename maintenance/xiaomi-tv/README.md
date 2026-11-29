# 小米电视固定维护资料

2026-11-29设置入口更新：当前影视试用包为29版，首页／应用页按菜单键打开设置，“应用”向右也可到达齿轮；右上角信号源按钮已移除。默认Home与原配置保留。实机截图、旧包与验收见维护文档顶部。

2026-11-29 17:54更新：当前使用的影视试用包已升至28版，电影推荐由6部补至实测12部；手动刷新不限时，首页激活时才按6小时规则判断自动刷新。默认Home仍为保留的23版原生包。本轮说明与私有恢复依据见维护文档顶部。

这是长期保留的维护目录，包含说明、操作日志、恢复工具和必要快照。请勿当临时文件清理。

- [维护与恢复说明](TV-MAINTENANCE.md)：后续会话先读这里，含当前状态和完整操作命令。
- [详细操作日志](SESSION-OPERATIONS-2026-11-16_17.log)：保留历史操作，末尾记录本次目录迁移。
- [恢复旧方案及三连 Home](recovery/restore-previous-desktop.sh)
- [恢复小米原桌面](recovery/restore-xiaomi.sh)
- [完全恢复小米后再次启用旧方案](recovery/enable-living.sh)
- [迁移文件校验清单](MIGRATION-2026-11-17.json)

恢复所需脚本、安装快照、APK、壁纸和签名均已完整迁入 `recovery/`；脚本仍依赖项目下的 `cleanyourtv-living/custom-tools/` 源码。旧的 `tv-launcher-backup/` 目录已移除，请使用上述新入口。

**当前状态（2026-11-29 14:46）：当前客厅桌面已设为默认**。`com.ts.launcher` 已同签名更新为当前23版影视界面，系统Home、角色与前台一致；当前酒红黑壁纸和六个收藏已恢复。小米与独立tvstyle试用包停用并保留数据。Google桌面、Play商店和Play服务已按用户要求完整卸载。ADB从原厂设置按Home验证通过；本轮未测实体遥控器、待机及重启。最新证据见 [本轮私有验证](../../cleanyourtv-living/private/default-home-20261129/validation.json)，详细过程先读维护说明顶部。11月17日的备份按历史保留于 [原恢复记录](recovery/restore-stock-20261117-224632/README.md)。

- [以后切回本次完整自定义桌面](recovery/use-custom-desktop.sh)
- [再次切回小米桌面](recovery/use-xiaomi-desktop.sh)

下列旧守护入口及维护说明中的早期试验按历史保留；不要将旧山景守护方案当作本次完整自定义桌面。

本目录包含本机私有日志、快照和签名，仅供本地维护；本轮新增证据保存在被Git忽略的 `cleanyourtv-living/private/`。不要把维护目录整体打包、推送或公开。
