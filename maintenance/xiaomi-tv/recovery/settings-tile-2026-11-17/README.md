# 最终设置入口和添加卡片调整

2026-11-17 按用户纠正完成：

- 右上角为“桌面设置”，打开 LauncherSettingsActivity。
- 应用区已有的“设置”齿轮打开小米原厂设置，保留其图标及排序。
- 移除底部“添加应用”，保留顶部应用库。

主题移除上一轮 native_settings_button，启用 native_settings_tile=true；launcher_settings_button、library_button、app_library 均为 true，show_library_pill=false。源码已核实后者仅控制底部卡片，顶部按钮独立控制。

同签名更新 APK：launcher-settings-tile.apk。293 项单元测试通过，最终文字修改后重新运行 lint 和 assembleRelease。实际 ADB 点击及界面证据见 validation.json、header-open.xml、tile-open.png、final-home.png。壁纸字节和原生 HOME 保留；实体遥控器与系统重启未重测。

本轮前配置及壁纸在 before-*；最终配置在 after-config.json。若需回到最初未改入口的版本，使用 ../settings-button-2026-11-17/launcher-before.apk 及其中 before-config.json。不要用上一轮 launcher-native-settings.apk 作为最终版本。
