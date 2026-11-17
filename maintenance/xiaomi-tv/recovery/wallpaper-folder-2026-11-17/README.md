# 静态壁纸目录与入口调整

2026-11-17 按用户要求：

- 静态图片目录是 `/data/user/0/com.ts.launcher/files/static-wallpapers/`，来自应用 `getFilesDir()/static-wallpapers`，不是电脑目录。
- “选择自己的图片”打开现有统一风格浏览页，直接列出上述文件夹中可读的内置、已导入、缓存图片；支持 JPG/JPEG/PNG/WebP，显示友好名称。历史小米720p诊断重复副本继续排除。
- “静态壁纸”文字及布局保留，移除点击事件，设为不可点击、不可聚焦；海岸微光等上方焦点改回返回按钮，不指向这个静态标签。
- 确认选择返回编辑页；只有“应用壁纸”才保存，取消保留原壁纸和明暗。

文件路径解析限制于实际目录内，拒绝目录遍历及越界符号链接。没有新增媒体权限、变更全局显示或系统 Home。

当前安装包 wallpaper-folder.apk，安装前包 launcher-before.apk；原主题、原壁纸及系统状态在 before-*。同签名覆盖更新，保留数据。测试及实机验证见 validation.json，最终浏览页截图 final-folder.png。
