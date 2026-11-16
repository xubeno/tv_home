# 深红黑渐变静态壁纸

2026-11-17 按用户参考图替换当前完整原生桌面的背景。仅替换 wallpaper.jpg；横幅、布局、主题 JSON、主题 revision 与 Home 接管不变。旧山景壁纸已保留。

- 当前壁纸：[wallpaper-red-black.jpg](wallpaper-red-black.jpg)，1920×1080，110643 字节，单张静态 JPEG。
- [电视实际效果](after.png)
- [更换前壁纸](before-wallpaper.jpg)
- [更换前主题](before-config.json)
- [验证记录](validation.json)
- [完整生成提示词](prompt.txt)
- [生成原图](wallpaper-generated.png)

使用内置 imagegen 生成全新的背景，再用 sips 转为适合电视的 JPEG。提示词要点：左侧深红柔光自然过渡到右侧纯黑，保持空白，无文字、图标、景物或水印。参考图仅用于配色和风格，没有将其中的 UI 或水印烘焙进壁纸。

应用使用 content://com.ts.launcher.theme/wallpaper.jpg；通过 am start -W --activity-clear-task -n com.ts.launcher/com.gathin.tvhome.MainActivity 刷新，没有 force-stop。Config.load 同时更新已启用的内部启动壁纸缓存；未直接读取私有缓存字节，也未为本次换图重复执行完整重启。

旧包守护方案的数据没有改动，恢复旧方案仍使用其原山景壁纸。只回退本次壁纸时，可将本目录 before-wallpaper.jpg 通过同一 provider 写回，然后以相同命令重建 Activity；不要重写 config.json 或 theme_revision。
