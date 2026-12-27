<p align="center"><a href="BUILD.md">English</a> | 简体中文</p>

# 构建、签名与测试

## Android 构建

### 环境要求

- **JDK 17** 或兼容的更新版本
- **Android SDK Platform 37.0 和 37.2**
- Gradle **9.9.3**（已通过 Gradle Wrapper 附带）
- 按需配置 `JAVA_HOME` 和 `ANDROID_HOME`；首次拉取未缓存依赖需要联网

### 构建命令

```bash
(cd ../FuyaoUI && ./gradlew :core:publishReleasePublicationToStagingRepository :ui:publishReleasePublicationToStagingRepository :liquidglass:publishReleasePublicationToStagingRepository)
cd android

# macOS 可选步骤，使用须遵守 Apple 字体许可
bash scripts/copy-macos-font.sh

# 依次执行动效常量检查、JVM 单元测试、Harmony DOM 兼容测试、Debug/Release Lint 与 APK 构建
bash scripts/build-macos.sh
```

本地默认打包签名 Beta（Gradle 的 debug 变体），仅按明确要求或正式发布流程构建 Release。推送到 `main`、`beta`、`beta/**` 或推送 `vY.M.P-beta…` 标签时，GitHub Actions 仅打包可调试的签名 Beta，产物保存在 Actions，不创建 Release。只有正式版本标签 `vY.M.P` 进入发布流程。

默认输出至 `android/app/build/outputs/apk/debug/`。将 `--release` 作为脚本首个参数时，正式包输出至 `android/app/build/outputs/apk/release/`。失败时返回非零退出码，排查时先看第一条报错。需要清理构建产物时，在 `android/` 下执行 `./gradlew clean`。

### 通过 ADB 安装

在 `android/` 目录下执行以下脚本，可将最新构建的 universal Release APK 安装到已授权设备：

```bash
python3 - <<'PYAPK'
from pathlib import Path
import json, subprocess
metadata = Path('app/build/outputs/apk/release/output-metadata.json')
artifacts = json.loads(metadata.read_text())['elements']
apk = metadata.parent / next(item['outputFile'] for item in artifacts if not item['filters'])
subprocess.run(['adb', 'install', '-r', str(apk)], check=True)
PYAPK
```

安装成功会输出 `Success`。如果提示签名冲突，请使用原来的签名密钥重新构建以保留应用数据。

### 构建变体与签名

| 变体 | 应用 ID 后缀 | 签名方式 |
| --- | --- | --- |
| Beta | `.beta` | 本机调试密钥 |
| Release | 无 | 已配置私钥，缺失时回退本机调试密钥 |

参考 [android/signing.properties.example](../android/signing.properties.example) 创建被 Git 忽略的 `android/signing.properties` 即可启用私有签名。签名变体启用 APK v1 和 v2 签名。Release 构建启用 R8 代码混淆与资源压缩。

### 共享版本与 APK 命名

Android 与 Apple 共用 [shared/Version.xcconfig](../shared/Version.xcconfig) 中的产品版本号。Android 从共享配置读取构建序列，每次构建递增一次，同次构建的所有变体和 ABI 共用该序号。APK 涵盖 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 与 `universal`：

```text
FuyaoPhotos-<包名>-<版本>(1B<序号>)-<ABI>-<变体>.apk
```

### 发布基线校验

在仓库根目录使用工作流固定的 FuyaoUI 版本。用 GitHub CLI 登录后，第一条命令读取最近一次正式发布的标签、两种渠道的附件及 SHA-256 清单。完成同一批签名 Beta 和 Release 构建后，运行第二条命令核对各 ABI 的包名、构建号、签名和调试状态。

```bash
python3 ../FuyaoUI/tools/android_ci.py baseline FuyaoPhotos .
python3 ../FuyaoUI/tools/android_ci.py check FuyaoPhotos . both
```

次版本号决定正式构建字母（0 对应 A，25 对应 Z，26 对应 AA）。校正字母时保留补丁序号。按包名分别检查 versionCode 严格递增。核验不通过时停止发布，保留本地计数器。新版本正式发布后，确认签名和附件摘要，再给第一条命令追加 `--write`，复查版本、构建号、累计计数和安装版本码的差异后提交。单独的标签或试包不能作为发布回执。

Apple 端保留独立的累计计数。Beta 使用上一正式版本及其 Train，正式构建按目标次版本计算字母。执行 `python3 apple/scripts/test-build-number.py` 核对两个渠道、并发预约和升段。

### Android 测试

- `bash android/scripts/build-macos.sh` 会运行 JVM 单元测试和 Android Harmony DOM 兼容性测试。
- 连接已授权真机后，在 `android/` 下执行 `./gradlew :app:connectedDebugAndroidTest` 可运行渲染与媒体真机测试（HDR 用例需要 Android 14+）。主机端测试不能替代真机验证。

## Apple 构建

`apple/` 目录包含原生 SwiftUI 客户端，最低支持 iOS、iPadOS 和 macOS 26，使用 Xcode SDK 27 编译：

```bash
# 如系统默认 Xcode 不含 SDK 27，可通过 DEVELOPER_DIR 按次指定
bash apple/scripts/build.sh
```

脚本会校验动效常量、多语言资源和构建号工具，运行 SwiftPM 测试套件（`Packages/PhotoMapCore` 与主包测试）和卡片测试，并在 `apple/.build/` 下编译未签名的 macOS 与 iOS Simulator Release 目标。
