# FuyaoPhotos

按下列主题先读[专项约定](agent-guides/topics.md)相关二级节，含调用方、测试和构包。两端交付和平台专项另见下方入口。签名顺序、预约与 ABI 计数见构建节。
- 卡片、照片、镜头、元数据、GPS 与字体
- 构建计数、打包、签名和 CI
- 文档、许可、仓库资料及 Release
- PhotoMap、坐标与媒体兼容

- 中文沟通和文案不滥用斜杠并列概念；需要使用时一律用半角 `/`，不用全角斜杠。也可根据语义使用“和”“或”“及”或顿号。路径、URL、代码和必须保留的原文标识按原格式书写。
- 中文正文保留大陆常用句读，英文采用英文标点；英文术语、单位、版本和技术参数的括注使用半角括号，中英文及数字之间按语义留空格。中文范围优先写“至”，紧凑技术范围用半角连字符。保留代码、资源键、格式占位符、协议字面量、数学符号和第三方许可原文，不做全字符宽度转换。
- 使用当前仓库，不向现有工程重复执行迁移。

## 专项规则

- 涉及照片导入、解码、镜头、元数据、色彩、卡片文字、原生捕获、保存及导出时，先读[照片与导出约定](agent-guides/照片与导出约定.md)。
- 涉及页面、媒体交互、导航、平台适配、图标或动效时，先读[页面与交互约定](agent-guides/页面与交互约定.md)。跨领域改动并读两份附录。Apple 专项另见 [Apple 规则](apple/AGENTS.md)。

## 共同约束

- 使用官方 Gradle Wrapper。`bash android/scripts/build-macos.sh` 覆盖单元测试、Debug/Release Lint 和构建，支持追加 Gradle 参数。SDK 检测同时兼容 `android-37` 与 `android-37.0`。
- 每轮 Android 或 Apple 源码修改完成并通过相应验证后，执行两端打包脚本生成安装文件 (Android `bash android/scripts/build-macos.sh`、Apple `bash apple/scripts/build.sh`)，作为该轮交付的一部分。交付记录应包含构建号与产物路径。
- 普通 Release 优先使用 `android/signing.properties` 的私钥；缺失时按其他 Fuyao 项目使用本机调试签名，明确标为本地构建，不称为私钥正式签名。普通签名包启用 v1/v2；debugUnsigned/releaseUnsigned 始终不签名。构建成功不能替代设备导入、预览、导出、分享和视觉验收。
- 文档使用英文及简体中文双语 README 和平行更新日志。区分本次验证与历史记录。

## 版本号与升级规则
Verify baseline, batch & repo exceptions. Explicit target wins. Unpadded decimal Y.M.P. New Y=(target year+1)%100. Existing Y changes only by explicit annual/target request. Annual +1 resets M,P. Judge maturity, cumulative unreleased behavior, architecture/data compatibility, impact, risk & checks, never counts/labels.
M: present reviewable changes, old/new, basis & impact. Ask unless preapproved. Only with approval M+1,P=0. Pending: continue authorized work without bump or patch substitution. Small deliverable fix: auto P+1. Highest bump once/batch, higher fields unchanged, 9→10. No bumps for builds, retries, commits or non-product changes.
Sync manifests/locks via canonical tools. Flag conflicting automation, never bypass approval. Keep build counters/trains, versionCode, protocol/API, content and dependency versions independent. Align new release titles/commits/logs and tags. Display may omit only zero P. Preserve history. Report before/after or unchanged, authority/rationale & verification.

## 本地提交约定

- 每次完成一轮代码、配置或文档修改后，先执行与改动风险相称的验证，再编写清晰的 commit message 并主动完成本地 Git 提交，无需重复询问。
- 一轮包含多个独立功能或修复时，按可独立审查的逻辑批次拆分提交；commit message 概括实际改动及必要验证结果，不夸大完成状态。
- 只有用户明确要求准备或发布 Release 时，才修改 `README.md`、`README_ZH.md`、各平台 README 和 `CHANGELOG.md`/`CHANGELOG_ZH.md`，编写发布说明、使用 `chore(release)` 提交、创建/移动版本标签、创建 GitHub Release 或上传附件。平时开发状态写入被忽略的 `docs/`，普通功能/修复仍按范围提交。
- 只提交当前任务相关改动，不夹带用户已有的无关改动、凭据、字体二进制、未明确选入 README 的参考照片、APK 或构建缓存。未经明确要求不推送远端。
- 私人设计稿和中间记录不随源码提交，只有本地记录变化时不创建空提交。

## 版本与发布边界

- GitHub 历史发布基线为 `27.0`。两端产品版本依“版本号与升级规则”评估。本地构建或提交不能称作已发布。Android 与 Apple 分别随实际构建递增计数，不因调整营销版本或整理 Git 历史而重置。
- 两端产品版本只改 `shared/Version.xcconfig` 中的 `MARKETING_VERSION`。Android Gradle、Apple Debug 和 Release 配置及构建号脚本共用该值，27.1.x 保持 1B，两端独立计数。
- 已发布版本、标签和附件须保留。历史调整须有当次明确授权，先备份并核实远端提交和最终代码树，禁止无条件强推。

- Apple 客户端最低支持 iOS/iPadOS/macOS 26，仅通过 App Store/TestFlight 分发。需提供另存为新照片与更新相册原照片两种保存选项。

## 已确认的后续规划

- 产品已于 2026-09-23 改名为 Fuyao Photos：本地目录、GitHub 仓库与应用显示名均使用新名称，Android 导出目录为 `Pictures/FuyaoPhotos`；应用 ID、签名与构建计数保持连续，内部资源名 (如 `Theme.FuyaoPhotoInfo`) 不因改名重命名。

- 网站集成目标为同级 FuyaoHomepage；采用可配置 Base URL、账号和密码的相册管理接口，不把某个站点地址或凭据硬编码进客户端。
- 以本节的规划为准，不沿用旧方案。计划不得写成已实现或已部署。

## 平台目录与 Apple 验证

- Android 工程及平台脚本集中在 `android/`，Apple 工程集中在 `apple/`；根目录仅保留共享素材、公开文档、CI 与跨平台工具。不要在根目录重新创建第二套 app/Gradle 工程。
- Apple 使用 SDK 27 编译，最低兼容 iOS/iPadOS/macOS 26；本项目可使用 xcodebuild 和 swift test 命令行验证。以 DEVELOPER_DIR 按次选择 Xcode，不修改系统全局选择；折叠/窗口场景优先核对 27.1，再做 27.2 编译兼容检查。SDK 编译通过不等于折叠设备运行通过。

Public-safe rules only: relative paths, sanitized examples. Keep personal settings, credentials, device IDs, internal endpoints and ops notes out. Check diff and references before commit. Preserve safety checks.
