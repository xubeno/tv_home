# 设置按钮直达小米原厂设置

2026-11-17：保留完整自定义桌面、深红黑壁纸、布局和原生 Home。单击顶部“设置”打开小米原厂设置；长按后选择“简洁桌面设置”仍能管理桌面。

主题仅增加 `native_settings_button=true`。原签名同包更新，293 项测试及 lint 通过。ADB 实际点击、长按及桌面设置入口已验证，实体遥控器及完整重启未重测。见 validation.json 及实际截图。

回退按钮：通过 `content://com.ts.launcher.theme/config.json` 写回 before-config.json，再用 `am start -W --activity-clear-task -n com.ts.launcher/com.gathin.tvhome.MainActivity` 重建界面。原 APK 为 launcher-before.apk，新 APK 为 launcher-native-settings.apk；同包安装保留数据。

本轮最初误解为恢复小米桌面，restore-xiaomi.sh 撤销原生接管后，因小爱无障碍校验冲突停在完整恢复写入前。用户澄清后，activate.py 已恢复原生桌面。取消收据在 cancelled-restore-receipt.json；首次安装快照 before/after 未改，状态回 recorded，无待执行恢复计划。
