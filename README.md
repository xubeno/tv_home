# TV Home

基于 CleanYourTV 的 Android TV 客厅桌面定制项目，包含桌面源码、设备适配工具，以及小米电视的本地维护与恢复资料。

源码位于 [`cleanyourtv-living/`](cleanyourtv-living/)，完整功能介绍见 [CleanYourTV 客厅版说明](cleanyourtv-living/README.md)。本文件作为整个仓库的导航和开发入口。

## 主要功能

- **客厅桌面**：常用应用收藏、应用库与排序、个人壁纸轮换、闲置时钟，以及遥控器方向键操作。
- **影视桌面（可选构建）**：提供“电视／首页／应用”三个分页，支持影视推荐和内置直播；通过用户自己的 M3U／TXT 频道列表播放与选台。
- **设备适配与恢复**：提供 ADB 安装、设备检查、Home 配置、状态快照和恢复工具；指定小米机型支持三连 Home 双向切换。
- **可选扩展**：TV Companion、SmartTube 补丁及个人网络配置迁移，具体见 [可选模块](cleanyourtv-living/docs/OPTIONAL-MODULES.md)。

标准桌面构建不申请联网权限；影视桌面显式启用网络及 Media3 播放依赖。直播源、网络订阅和账号由使用者自行提供。

## 目录结构

```text
tv_home/
├── cleanyourtv-living/       # CleanYourTV 客厅版源码与文档
│   ├── launcher/            # Android 桌面，含可选影视／直播界面
│   ├── companion/           # 独立 TV Companion 与配套脚本
│   ├── custom-tools/        # 安装、Home 适配及电视维护工具
│   ├── integrations/        # SmartTube 等外部项目集成
│   ├── docs/                # 构建、安装、功能、兼容性及验证说明
│   ├── scripts/             # 公开源码检查、导出和 APK 体积检查
│   └── themes/              # 主题说明与资源
└── maintenance/xiaomi-tv/   # 本机维护记录、设计资料及恢复材料
```

## 本地构建

环境要求：JDK 17、Python 3.12、Android SDK Platform 36、Build Tools 35.0.0 和 platform-tools。项目使用 Gradle Wrapper 8.14.3 与 Android Gradle Plugin 8.12.0；首次构建需要联网下载依赖。

通过 `ANDROID_HOME` 指定 Android SDK，或在 `cleanyourtv-living/launcher/local.properties` 中设置 `sdk.dir`。该文件仅供本地使用，不提交到仓库。

以下命令从本仓库根目录开始，在 PowerShell 中执行：

```powershell
Set-Location cleanyourtv-living

# 标准桌面：单元测试、静态检查和 APK 构建
.\launcher\gradlew.bat -p launcher --no-daemon testReleaseUnitTest lintRelease assembleDebug assembleRelease

# Python 适配工具测试
python -m unittest discover -s custom-tools -p 'test_*.py' -v
```

macOS / Linux 可将 `.\launcher\gradlew.bat` 替换为 `sh launcher/gradlew`。APK 输出目录为 `cleanyourtv-living/launcher/app/build/outputs/apk/`：Debug 包可直接用于开发安装，未配置签名时 Release 包为未签名 APK。

### 可选影视／直播构建

在 `cleanyourtv-living/` 目录执行：

```powershell
.\launcher\gradlew.bat -p launcher --no-daemon -PtvStyleHome=true -PlauncherApplicationId=com.gathin.tvhome.tvstyle testReleaseUnitTest lintRelease assembleDebug assembleRelease
python scripts/check_apk_size.py --tv-style
```

该命令使用独立试用包名。向已有安装覆盖升级前，需核对包名和签名；不要直接套用本机维护记录中的默认 Home 包名。

正式签名通过 `CYT_STORE_FILE`、`CYT_STORE_PASSWORD`、`CYT_KEY_ALIAS`、`CYT_KEY_PASSWORD` 四个环境变量配置。完整构建、Companion、签名和源码导出步骤见 [构建说明](cleanyourtv-living/docs/BUILD.md)。

## 安装与设备适配

先阅读 [安装指南](cleanyourtv-living/docs/INSTALL.md) 和 [实际兼容范围](cleanyourtv-living/docs/LOCAL-FORK-COMPATIBILITY.md)，再开启电视 ADB 并授权电脑。建议先作为普通应用安装，确认界面与遥控器操作，再按机型配置 Home。

在 `cleanyourtv-living/` 目录，将下列占位符替换为实际设备标识和已签名 APK 路径：

```powershell
python custom-tools/clean_install.py install --serial TV_SERIAL --apk PATH_TO_SIGNED_APK
```

源码最低支持 Android 8，但不代表所有电视均支持 Home 接管或厂商屏保适配。现有实测基线为小米 S Pro 75 Mini LED（MiTV-MFTR0）、Android 14、固件 `OS3.0.101.0.UFTMATV`；其他设备按 [逐机适配指南](cleanyourtv-living/docs/LOCAL-FORK-AGENT-GUIDE.md) 单独验证。

## 文档入口

| 内容 | 文档 |
|---|---|
| 功能与使用方式 | [项目介绍](cleanyourtv-living/README.md)、[完整功能清单](cleanyourtv-living/docs/FEATURES.md) |
| 构建与安装 | [构建和签名](cleanyourtv-living/docs/BUILD.md)、[安装与恢复](cleanyourtv-living/docs/INSTALL.md) |
| 影视与直播 | [影视推荐](cleanyourtv-living/docs/VIDEO-RECOMMENDATIONS.md)、[内置直播](cleanyourtv-living/docs/LIVE-TV.md) |
| 主题和可选功能 | [主题指南](cleanyourtv-living/docs/THEMES.md)、[可选模块](cleanyourtv-living/docs/OPTIONAL-MODULES.md) |
| 兼容性与验证 | [兼容范围](cleanyourtv-living/docs/LOCAL-FORK-COMPATIBILITY.md)、[已知限制](cleanyourtv-living/docs/KNOWN-LIMITATIONS.md)、[验证记录](cleanyourtv-living/VERIFICATION.md) |
| 本机维护 | [小米电视维护入口](maintenance/xiaomi-tv/README.md)、[维护与恢复说明](maintenance/xiaomi-tv/TV-MAINTENANCE.md) |
| 参与开发 | [贡献说明](cleanyourtv-living/CONTRIBUTING.md)、[安全与隐私](cleanyourtv-living/SECURITY.md) |

`maintenance/xiaomi-tv/` 包含设备相关日志、快照、恢复包和签名材料，仅供本地维护，不应整体打包或公开。维护本机电视前，先阅读维护与恢复说明顶部的最新状态；历史试验记录不代表当前配置。

## 许可与来源

核心基于 CleanYourTV，部分 Home 适配沿用 Aerial 定制工作，内置直播参考天光云影。新增代码采用 MIT；字体、播放器及其他第三方内容遵循各自许可证。详见 [MIT 许可证](cleanyourtv-living/LICENSE)、[Aerial 许可证](cleanyourtv-living/LICENSE-AERIAL) 和 [第三方来源与许可](cleanyourtv-living/THIRD_PARTY_NOTICES.md)。
