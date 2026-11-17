# 统一风格的原厂壁纸图片浏览页

2026-11-17 用户要求给“选择自己的图片”添加独立浏览页，随后明确要定位小米原生壁纸对应的图片来源，不是读取整个电视相册。

已定位：原生图库包 `com.mitv.gallery` 的 raw 资源 `wallpaper_1`～`wallpaper_5`，每张为1920×1080；另有同名 `_720p` 副本，浏览页排除重复低分辨率副本。它们不是电脑上的普通图片文件夹。直接通过 Android 的 PackageManager / Resources 公开接口读取安装应用资源，按需缓存至本桌面的私有 static-wallpapers 目录，文件名 `xiaomi-wallpaper_N.jpg`；不改原厂应用或原厂图库设置。

页面保持壁纸页的深色、浅蓝选中边框、线条图标和主按钮：左侧三列图片网格，右侧大图预览与“使用这张图片”，底部返回提示和“从其他位置选择”。确认后返回原壁纸页，可调节明暗；按“应用壁纸”才保存，返回取消。已保存的原生图片选择可在重开壁纸页和浏览页时读取。

其他个人图片继续通过明确点击“从其他位置选择”使用系统单张图片选择器。未添加 READ_MEDIA_IMAGES、READ_EXTERNAL_STORAGE、整个相册授权或联网权限。

本轮APK `wallpaper-gallery.apk`，安装前包 `launcher-before.apk`。使用同包同签名覆盖更新，保留全部数据。回退只需同签名安装 launcher-before.apk 并重建 MainActivity；请勿卸载或清数据。备份主题与原始壁纸在 before-*，状态在 before-state.json。

初次调查曾只读尝试 adb pull 原厂图库APK，电视拒绝读取；未绕过该文件访问限制。随后的标准公开资源API在桌面应用内读取成功。早期诊断版本曾把5份720p副本也列出，最终版已限定5张原始资源。catalog-log.txt 是私有本机诊断，原厂图片未捆绑入源码、APK或公开文件清单。

测试及最终实机验收见 validation.json。final-gallery.png 为最终页面截图。测试过程中保持原壁纸及明暗，未改全局显示、Home、屏保、小爱、网络配置，未root、卸载、清数据或重启。实体遥控器、冷启动不冒充已测。
