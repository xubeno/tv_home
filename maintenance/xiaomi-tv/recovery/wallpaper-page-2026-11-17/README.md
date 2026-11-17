# 独立壁纸页：已安装到电视

2026-11-17 按用户确认的“独立壁纸页”实现并安装，同包 `com.ts.launcher`、原签名更新，未清除应用数据或重配 Home。

入口：右上角 **桌面设置 → 桌面壁纸**。左侧预览，右侧四款本地静态图，可选主题、已导入图片或自己的照片。滑块左右每次调节 5%，0% 为原图亮度，最高压暗 90%。先预览，按“应用壁纸”保存；返回取消。

自己的图片通过系统选择器导入，不申请整个媒体库权限。本机 OPEN_DOCUMENT 只有 DocumentsStub，代码跳过它，实际使用系统 MediaProvider 的照片选择器。选图后复制、处理 EXIF 旋转、限制解码内存、按 16:9 裁切并保存为最高 1920×1080 JPEG，最大源图 32 MiB。导入后的图片不依赖原图或电脑在线。

当前已应用 **晨雾山峦 / 压暗 15%**，存于应用私有 static-wallpapers 及 launcher_settings 偏好；外部 config.json、原深红黑 wallpaper.jpg 均逐字节保留。当前 APK：wallpaper-page.apk，安装前 APK：launcher-before.apk。原生 Home、原厂小爱无障碍、屏保及其他包停用状态均与本轮前一致。

验证：298 项单元测试、lint、Release 构建通过，APK 在 768 KiB 预算内。实际 ADB 点击与方向键验证系统选图、导入、移除受控测试原图后显示、同签名更新后保留、返回取消、0%/60% 明暗像素变化、应用及重开后的 15% 保留。验证记录在 validation.json；final-editor.png、final-home.png 为最终真实效果。实体遥控器、系统重启及断电启动未重测。

受控测试使用原壁纸副本，公共目录中的测试源图及其 MediaStore 记录已移除；没有选择或修改电视原有个人照片。导入测试得到的红黑副本保留在“已导入图片”里，可用作旧风格。系统照片选择器原始截图含本机照片缩略图，仅本地保存，不公开。

回退：同签名安装本目录 launcher-before.apk，再以 `am start -W --activity-clear-task -n com.ts.launcher/com.gathin.tvhome.MainActivity` 重建桌面；旧版本会忽略本次新增的私有选图与明暗设置并使用保留的原主题。不要卸载或清除数据。已导入文件仍留存，以便重新升级。

本轮新增公开源码已加入 public-files.json。额外源码导出预检报告了此前已有的五个未列入清单文件（不是本轮新增文件），本次未扩大其公开范围或执行发布。全工程 APK 尺寸脚本因未构建未改动的 companion 停止；已独立检查本轮 launcher 尺寸通过。
