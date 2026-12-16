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

每种类型提供四个架构包及一个通用包，用 `output-metadata.json` 选择 APK。GitHub 版本标签构建同时提供 Release 和 Debug，分别验证发布证书与开发证书。Debug 和 Debug Unsigned 带右上角标及异常报告。未签名包仅供单独构建。签名配置见 FuyaoUI 的 `docs/Integration_ZH.md`。

构建产物输出在 `android/app/build/outputs/apk/debug/` 和 `android/app/build/outputs/apk/release/`。失败时返回非零退出码，排查时先看第一条报错。需要清理构建产物时，在 `android/` 下执行 `./gradlew clean`。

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
| Debug | `.debug` | 本机调试密钥 |
| Debug Unsigned | `.debug.unsigned` | 无 |
| Release | 无 | 已配置私钥，缺失时回退本机调试密钥 |
| Release Unsigned | `.unsigned` | 无 |

参考 [android/signing.properties.example](../android/signing.properties.example) 创建被 Git 忽略的 `android/signing.properties` 即可启用私有签名。签名变体启用 APK v1 和 v2 签名，Unsigned 变体需要自行签名后安装。Release 构建启用 R8 代码混淆与资源压缩。

### 共享版本与 APK 命名

Android 与 Apple 共用 [shared/Version.xcconfig](../shared/Version.xcconfig) 中的产品版本号。Android 当前使用 **1B** 构建序列，每次构建递增一次，同次构建的所有变体和 ABI 共用该序号。APK 涵盖 `arm64-v8a`、`armeabi-v7a`、`x86`、`x86_64` 与 `universal`：

```text
FuyaoPhotos-<包名>-<版本>(1B<序号>)-<ABI>-<变体>.apk
```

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
