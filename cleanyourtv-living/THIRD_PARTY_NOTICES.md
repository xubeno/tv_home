# 来源、许可与分发边界

| 内容 | 固定来源 / 许可 |
|---|---|
| CleanYourTV 核心、选定工具 | Gathin23/cleanyourtv @ f592b6d2db0cfa0e28779660f25ff65386a5ff9b；根 LICENSE（MIT） |
| Aerial 定制迁移的基础 | pengchujin/aerial-tv @ 2f54aafa3aba8ba6f8d588b6983a45198cea12b4；LICENSE-AERIAL（MIT） |
| Outfit 字体 | launcher/FONT-LICENSE-OFL.txt；OFL-1.1 |
| 新增适配工具、文档、SVG功能示意与网络/Companion源码 | MIT；保留仓库及 companion/LICENSE 的署名 |
| SmartTube 源补丁涉及原代码 | integrations/smarttube/LICENSE；MIT；补丁不附带品牌替换图片或完整客户端 |
| 内置直播的源解析、播放与换台逻辑 | yaoxieyoulei/mytv-android（天光云影）@ 00893f81017efca8b1c1da6a842b5e4d432597f5；Java 适配，保留 [MIT 许可](licenses/MYTV-ANDROID.txt)；具体文件和边界见 [直播说明](docs/LIVE-TV.md) |
| 直播构建使用的 Media3 1.8.1 | AndroidX Media3，Apache-2.0；通过 Google Maven 获取，不携带第三方 APK 或 IJK 原生库 |
| Gradle wrapper / AndroidX / Android SDK / 测试工具 | 各自原许可证；不因本仓库 MIT 改变；随附 wrapper 内原许可证另见 [GRADLE-WRAPPER.txt](licenses/GRADLE-WRAPPER.txt) |
| 独立电视网络客户端及其构建适配 | integrations/clashmeta-tv，GPL-3.0；基于 MetaCubeX/ClashMetaForAndroid v2.11.36 @ 043a6072225405b285a73e3d7b7e53431ccfc04c；来源、官方原生构建输入和边界见[说明](integrations/clashmeta-tv/README.md)，保留[GPL许可](integrations/clashmeta-tv/LICENSE)；不含 APK、原生库或个人配置 |
| 桌面的电视网络入口与单包变体 | 本分支 TvVpnEntry 保留MIT；标准变体只使用Android VPN状态与显式Activity。`tvVpnEmbedded=true`直接链接GPL模块，组合APK按GPL-3.0提供并保留桌面MIT署名；不再有独立Clash应用入口 |

最初导入的文件、来源哈希见 [source-provenance.json](docs/source-provenance.json)。该记录对应公开化前输入；发布包内 SOURCE-MANIFEST.json 是最终逐文件哈希。未携带上游完整 addons/examples/themes/维护机器人，是聚焦核心的独立分发，不是全量上游镜像。

原项目：[CleanYourTV](https://github.com/Gathin23/cleanyourtv)、[Aerial](https://github.com/pengchujin/aerial-tv)、[SmartTube](https://github.com/yuliskov/SmartTube)。原始源文件注释中的上游文档/issue指向它们，不能解读为本分支已验证。

不分发作者的怪兽公司/其他电影图、Google YouTube 原包图标、私人壁纸视频、个人网络、账号、设备日志/快照、签名及 ADB 密钥。公开默认只有代码生成的深色界面与配置；docs/assets/hero.svg 为手工矢量功能示意，非实机截图，不含 App 品牌图形。

商标/品牌归各自所有。本项目没有厂商或 Google 官方认证/合作声明。参考官方资料：[Gradle license](https://github.com/gradle/gradle/blob/master/LICENSE)、[Android signing](https://developer.android.com/studio/publish/app-signing)。
