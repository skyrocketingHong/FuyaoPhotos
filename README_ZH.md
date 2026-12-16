<p align="center"><a href="README.md">English</a> | 简体中文</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/readme/icon_dark_512.png">
    <source media="(prefers-color-scheme: light)" srcset="assets/readme/icon_light_512.png">
    <img src="assets/readme/icon_light_512.png" width="128" height="128" alt="Fuyao Photos 应用图标">
  </picture>
</p>

<h1 align="center">Fuyao Photos</h1>

<p align="center">直接嵌在照片里的紧凑磨砂拍摄信息卡。</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4" alt="Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0--only-blue" alt="AGPL-3.0-only"></a>
</p>

Fuyao Photos 会在照片角落叠加一张圆角磨砂拍摄信息卡，直接呈现机型、镜头、地点、摄影者与曝光参数，不需要给照片额外加白边。导出时保持原图分辨率，并保留支持的 JPEG Ultra HDR 增益图与动态照片音视频。

## 效果展示

### 导出样例

香港海滨 · 小米 17 Ultra · 徕卡 75–100 mm 长焦。点击查看 **4080 × 3072** 原尺寸导出图。

<p align="center">
  <a href="assets/readme/sample-hong-kong.jpg"><img src="assets/readme/sample-hong-kong.jpg" width="960" alt="香港海滨照片，右下角圆角信息卡展示小米 17 Ultra、徕卡 75-100 mm 长焦镜头及拍摄参数"></a>
</p>

### 设计参考（Apple 发布会截图）

以下三张 **2560 × 1440** Apple 发布会截图是信息卡排版的视觉参考，点击可看原尺寸版本。

<table>
  <tr>
    <td align="center"><a href="assets/readme/apple-keynote-portrait.png"><img src="assets/readme/apple-keynote-portrait.png" width="300" alt="Apple 发布会参考：人物肖像与右下角信息卡"></a><br>人物肖像</td>
    <td align="center"><a href="assets/readme/apple-keynote-night-sky.png"><img src="assets/readme/apple-keynote-night-sky.png" width="300" alt="Apple 发布会参考：星空与右下角信息卡"></a><br>星空</td>
    <td align="center"><a href="assets/readme/apple-keynote-stairs.png"><img src="assets/readme/apple-keynote-stairs.png" width="300" alt="Apple 发布会参考：楼梯场景与右下角信息卡"></a><br>楼梯场景</td>
  </tr>
</table>

Apple 与画面署名摄影者保留各自的图片权利，详见[素材来源与权利说明](assets/readme/README.md)及 [Apple 相关声明](#apple-相关声明)。

## 主要功能

- **照片内磨砂信息卡**：在画面内叠加圆角半透明卡片，展示设备、摄影者、地点、镜头和拍摄参数。
- **自动读取 EXIF 与地名**：解析照片 EXIF 信息和 GPS 地点，所有显示字段都可以手动修改。
- **批量编辑**：一次最多选择 50 张照片，横向滑动切换，每张照片独立保存文字与样式，最后一键导出。
- **样式与自定义字体**：可调卡片大小、字号、透明度、模糊、圆角和边距，并支持导入 `TTF`、`OTF` 或 `TTC` 字体（最大 10 MB）。
- **镜头配置与默认署名**：保存默认摄影者名称，按机型自定义镜头名称、等效焦段与变焦倍率，并支持扫描本机 Camera2 硬件辅助匹配。
- **原尺寸、HDR 与动态照片导出**：支持原图对比、100% 缩放查看、动态照片视频播放和 HDR 预览切换；按原分辨率导出 JPEG（质量 0 至 100，默认 100）或 8 位 PNG，编辑封面时保留支持的 JPEG Ultra HDR 增益图与动态照片原编码音视频，不转码视频。
- **本地处理与分项隐私控制**：全部渲染在本地完成；EXIF 拍摄参数、定位（默认关闭）和拍摄时间可分别开关，并同步作用于内嵌视频。

## 快速开始

### 下载安装（Android）

前往 [Releases](https://github.com/skyrocketingHong/FuyaoPhotos/releases/latest) 下载最新版本（不确定设备架构时选 **universal** 通用包）。支持 **Android 8.0 及以上**；HDR 显示需要 **Android 14+** 及兼容硬件。

### 基本使用

1. 打开单张或多张照片，从相册直接分享到 **Fuyao Photos**，或使用“从文件导入（原片）”保留完整的 HDR 与动态照片数据。
2. 调整文字和卡片样式；多图时左右滑动切换。
3. 点击“保存”，确认格式、JPEG 质量和元数据开关后导出。

Android 10 及以上默认保存到 `Pictures/FuyaoPhotos`，不会改动原片。镜头配置、支持格式、体积上限、字体和隐私说明详见[使用、导出与隐私说明](guides/USAGE_AND_EXPORTS_ZH.md)。

## 从源码构建

- **Android 环境要求**：JDK 17 及以上、Android SDK Platform 37（`android-37` 或 `android-37.0`），工程自带 Gradle 9.6.1 Wrapper。
- **快速构建 Android**：

```bash
cd android
bash scripts/build-macos.sh
```

脚本会自动检查动效常量，运行 JVM 单元测试、Harmony DOM 兼容测试、Debug 与 Release Lint，并将 APK 输出至 `android/app/build/outputs/apk/`。

ADB 安装、签名配置、构建变体、APK 命名规则、真机测试以及 `apple/` 目录下的原生 SwiftUI 构建方式（`bash apple/scripts/build.sh`，需 Xcode SDK 27）详见[构建、签名与测试](guides/BUILD_ZH.md)。

## 仓库结构

| 路径 | 说明 |
| --- | --- |
| `android/` | Android 客户端（Kotlin、Jetpack Compose、Material 3、Camera2、ExifInterface 1.4.2、AGP 9.2.1、compile/target SDK 37，应用 ID `ing.fuyaoskyrocket.photoinfo`） |
| `apple/` | 原生 SwiftUI 客户端，支持 iOS、iPadOS 与 macOS 26 及以上（使用 Xcode SDK 27 编译） |
| `shared/` | 共享产品版本（`Version.xcconfig`）、跨端交换格式规范、测试样例与动效常量契约 |
| `assets/` | 应用图标、SF Symbols 与 Material Symbols 功能图标及 README 展示素材 |
| `guides/` | 使用与导出规则、隐私说明及构建指南 |
| `scripts/` | 跨平台动效常量生成与工作区辅助脚本 |
| `third_party/` | 第三方组件声明与归属信息 |

## 相关文档

- [使用、导出与隐私说明](guides/USAGE_AND_EXPORTS_ZH.md)：镜头配置、HDR 与动态照片保留规则、限制、字体及隐私控制
- [构建、签名与测试](guides/BUILD_ZH.md)：Android 与 Apple 构建命令、签名方式、APK 命名及测试说明
- [交换格式规范](shared/formats/EXCHANGE_ZH.md)：`.fuyaophotos` 照片包与镜头配置 JSON 格式
- [原生动效、导航与外观实现](shared/motion/IMPLEMENTATION_ZH.md)：GPU 粒子离场、液态底栏与汇聚转场细节
- [字体配置与许可说明](android/app/src/main/assets/fonts/README.md)：可选的本地 Apple 字体搭配与许可边界
- [更新日志](CHANGELOG_ZH.md)：版本历史记录

## 许可证

原创源码采用 **AGPL-3.0-only** 许可证，详见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。字体、参考截图与示例照片保留各自权利。

## Apple 相关声明

Fuyao Photos 是独立第三方项目，与 Apple Inc. 无隶属或合作关系，非由 Apple 开发、赞助或认可。Apple、iPhone、macOS 等商标归 Apple Inc. 所有，其他名称与素材归各自权利人所有。

文中提及 Apple 产品、字体和视觉风格仅用于说明参考来源与实现方式。信息卡的尺寸比例依据参考图片估算，不属于 Apple 官方设计规范或资源。

SF Compact Rounded、SF Mono 等 Apple 字体仍受各自许可协议约束，不在本项目 `AGPL-3.0-only` 授权范围内。macOS 自带字体、本地复制脚本或 Git 忽略规则均不代表允许在 Android 中嵌入或分发这些字体。分发包含 Apple 字体的 APK 前，请取得相应许可，或改用系统字体及其他许可允许的字体。参见 Apple [商标使用指南](https://www.apple.com/legal/intellectual-property/guidelinesfor3rdparties.html)、[商标列表](https://www.apple.com/legal/intellectual-property/trademark/appletmlist.html)与[字体信息及许可条款](https://developer.apple.com/fonts/)。

## AI 辅助开发

本项目在开发过程中使用生成式 AI 协助编码。

[![Vibe PR](https://raw.githubusercontent.com/fenxer/llm-things/main/stickers/vibe-pr.svg)](https://github.com/fenxer/llm-things/blob/main/stickers/vibe-pr.svg)
