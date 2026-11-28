# 客厅桌面 · 试用版

2026-11-28，在本人 MiTV-MFTR0 / Android14 / OS3.0.28.0.UFTMATV 上并行安装。默认Home保持小米，未覆盖旧桌面。源代码在项目 cleanyourtv-living 内。

## 打开与卸载

```sh
adb -s 192.168.2.120:5555 shell am start -n com.gathin.tvhome.tvstyle/com.gathin.tvhome.MainActivity
```

按实体Home的系统目标仍是小米。若明确决定撤掉试用版，只卸载本次独立包：

```sh
adb -s 192.168.2.120:5555 uninstall com.gathin.tvhome.tvstyle
```

卸载会删除试用版自己的收藏、排序、壁纸数据；不影响旧桌面。此命令未执行。不要运行旧桌面恢复脚本来移除此独立试用版。

## 实现和验证

- 首页收藏横排、应用六列网格、按应用名或包名搜索、长按收藏/排序/详情、最近从桌面打开的应用、壁纸页与原厂设置入口。
- 无账号、影视推荐、继续观看同步或全网影视搜索；不依赖Google服务。首页图标来自本机安装应用，缺失横幅用既有原生绘制逻辑补全，未复制Google代码或资源。
- 回归与lint、具体APK哈希和签名见 build-validation.json / apk.json。
- 交互检查见 interaction-validation.json；停用GMS与商店时的本地功能通过，finally已恢复两个包的原启用状态。
- 日历启动/返回同卡片见 calendar-return.json；壁纸页打开取消见 wallpaper-check.json；收藏排序、增删与重建保留及默认Home见 final-state.json 与对应UI XML。
- 首页 home.png、全部应用 apps.png、本机搜索 search-results.png 均为电视实截。物理遥控器、HDMI画面声音、完整重启和长期稳定性未验收。
- 早期跳转试验的返回失败实际上是RecyclerView布局期间通知导致崩溃；最终直接在MainActivity内绘制，并使用稳定ID、无变化不重绑及安全延迟更新修复。不要把失败归因于固件不允许普通返回。

## 构建与签名

构建参数：`-PtvStyleHome=true -PlauncherApplicationId=com.gathin.tvhome.tvstyle`，优化Release。独立preview-signing.p12仅用于此试用包，不使用原Google签名或旧桌面签名；开发预览密钥仅本地保留，不对外发布。本目录含设备配置、截图和签名，不能随源码公开或整目录上传。

标准构建不传tvStyleHome，仍保留旧界面。新旧两种模式的条件生命周期测试分别已运行。
