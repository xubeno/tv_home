# 电视网络：Clash Meta 电视界面与桌面合包

本目录提供GPL-3.0电视界面和构建适配。单包构建把VPN服务、节点、订阅和全部电视页面合入桌面APK，盾牌通过包内Activity打开，不需要另装`org.cleantv.clash`，没有额外的Clash应用图标。此前32版使用独立客户端，独立构建方式保留供开发复现；不能将它称为已经合进桌面。

## 合进桌面安装包

先按下文固定输入准备源码与已校验官方APK，再从本仓库根目录执行：

```sh
python integrations/clashmeta-tv/prepare_embedded.py --source PRIVATE_SOURCE --apk PRIVATE_UPSTREAM.apk --sdk "$ANDROID_HOME"
sh launcher/gradlew -p launcher -PtvStyleHome=true -PtvVpnEmbedded=true -PtvVpnSource="$PWD/PRIVATE_SOURCE" :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease :vpn-ui:testReleaseUnitTest
python scripts/check_apk_size.py --embedded-vpn
```

该变体直接链接GPL模块，合包产物按GPL-3.0提供，并保留原桌面MIT署名；APK内含VPN许可和固定来源记录。源码中各文件原有许可不被删除。未开启`tvVpnEmbedded`的标准桌面与影视版仍按原依赖、权限及体积预算构建；内置版含原生内核和地理资源，使用独立128 MiB预算。实际设备的包名与升级签名须按原安装保留。

桌面主进程只建立必要上下文；地理资源解压和VPN服务绑定在进入网络功能时进行。VPN服务在同一APK的后台进程运行，没有独立应用入口。首次授权由Android识别为桌面应用，不能复用旧独立包的VPN授权。迁移时先备份、导入并验证新包，再清理旧客户端；不要先卸载再尝试找回订阅。

盾牌没有状态圆点，VPN启用后仅中间的勾变绿，轮廓沿用灰色及焦点样式。没有开机连接。

界面包含右侧快捷面板，以及网络状态、线路选择、订阅管理、更多设置四个全屏分类。快捷面板绑定实际配置中的分组；候选可以是节点或子分组。手动组按确定切换，长按子分组进入下一层，菜单键对当前组测速。自动测速、回退和负载均衡组展示实际策略，不作为手动选择器修改。

节点延迟来自内核：1–100 ms 绿色，101–200 ms 黄色，超过 200 ms 红色；未测速和超时灰色。延迟不代表影音吞吐。没有开机连接功能；待机重连仅恢复同一次 Android 启动期间手动开启的会话，需要已获系统 VPN 授权。

## 固定输入

- [Clash Meta for Android v2.11.36](https://github.com/MetaCubeX/ClashMetaForAndroid/tree/v2.11.36)，提交 `043a6072225405b285a73e3d7b7e53431ccfc04c`，原许可见 [LICENSE](LICENSE)。本目录新增客户端代码同样按 GPL-3.0 提供。
- [官方 ARMv7 release APK](https://github.com/MetaCubeX/ClashMetaForAndroid/releases/download/v2.11.36/cmfa-2.11.36-meta-armeabi-v7a-release.apk)，SHA-256 `bd500e3d04e619e8d85e8ca196c8fd42de285fc5d3811e4cd3ee5dc355cd7dea`。
- 适配脚本仅提取该已校验 APK 的两份 ARMv7 原生库和四份地理资源；Java/Kotlin 服务及电视界面从固定源码构建。原生库没有在这里重新编译；上游树中 Mihomo 子模块指向 `3f27ef39f8c96bbfbc8b0b9bb10f5c9ef60149d8`，不能据此宣称官方二进制已完成逐字节源码复现。
- JDK 17、Gradle 8.14.3、Android SDK 36 / Build Tools 35.0.0。客户端最低 Android 8.0，仅本次 ARMv7 构建；其他 ABI 需另行选取和校验对应官方输入。

## 本地构建

在工作区准备一次性、可修改的上游 checkout 和下载文件。`prepare.py` 会重写所列构建文件和电视覆盖文件，不要指向有个人改动的上游工作目录。

```sh
git clone --branch v2.11.36 --depth 1 https://github.com/MetaCubeX/ClashMetaForAndroid.git PRIVATE_SOURCE
curl --fail --location --output PRIVATE_UPSTREAM.apk https://github.com/MetaCubeX/ClashMetaForAndroid/releases/download/v2.11.36/cmfa-2.11.36-meta-armeabi-v7a-release.apk
python integrations/clashmeta-tv/prepare.py --source PRIVATE_SOURCE --apk PRIVATE_UPSTREAM.apk --sdk "$ANDROID_HOME"
gradle -p PRIVATE_SOURCE :app:testMetaReleaseUnitTest :app:lintMetaRelease :app:assembleMetaRelease --no-daemon
```

客户端使用上游固定的 AGP/Kotlin 依赖，版本来源仍是上游 catalog。适配将 Java 目标改为 17，移除 Go/NDK 构建和构建时地理文件下载。输出版本 `2.11.36-tv.1` / `21103601`。安装前自行签名；后续更新需同一私钥。桌面同签名时才可发送受 signature 权限保护的待机唤醒提示。不会修改系统 Home，也不要求卸载旧客户端。

Release 输出路径为上游目录的 `app/build/outputs/apk/meta/release/`。签名、安装包、个人配置和设备截图不进入公开源文件清单。本目录不包含官方 APK 或原生库；对外分发客户端时须一并履行上游和原生依赖的对应许可及源码义务。

## 配置与权限

支持 Clash/Mihomo YAML 文件和 HTTP(S) 订阅地址；不把单个 `vless://` 当作订阅 URL。具体代理协议由固定版本内核决定。文件导入执行内核校验，保存为本地快照；需要自动更新时使用订阅地址。订阅可新增、编辑、更新、切换、删除并设置更新周期。

导入后使用持久覆盖关闭外部控制器和 LAN 代理监听，不改原始输入文件。局域网直连、应用分流由 VPN 服务设置控制；分流变更重连后生效。首次 VPN 授权由用户在 Android 系统弹窗完成。

维护用的 `content://org.cleantv.clash.tvimport/configuration` 仅提供写入管道，受系统 `android.permission.DUMP` 保护，上限 8 MiB；不会把配置放到共享存储或 HTTP 服务。同权限的 `/subscription` 接受上限64 KiB的JSON，字段为名称 `name`、HTTP(S)地址 `url`、更新间隔毫秒 `interval`；由电视自身下载、校验成功后启用，不需要把令牌放在Intent或共享存储。状态调用仅向有调试权限的调用方返回文件／订阅各自待处理、通过、失败的布尔值。普通第三方App无权读写此通道。

首次下载取决于订阅地址的可达性：可直连的订阅无需先连接VPN。无法直连时，可以先在有可用网络的电脑上下载配置，通过私有文件通道导入、连接后，再添加原订阅地址用于后续更新；不把电脑临时代理地址写进电视的长期配置。

## 验证边界

纯逻辑测试覆盖延迟边界、分组递归与循环、订阅 URL、自动组不可手动修改以及跨启动不自动连接。实机验证必须另外记录内核导入、系统授权、节点连通、焦点与页面显示；一次成功导入不等于订阅中每个节点可用。实体遥控器、待机恢复、重启和其他机型没有测试时保持 `not_tested`。
