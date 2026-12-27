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

- 使用官方 Gradle Wrapper。`bash android/scripts/build-macos.sh` 覆盖单元测试、Debug/Release Lint 和 Beta 构建。首个参数 `--release` 选择正式版，支持追加 Gradle 参数。SDK 检测同时兼容 `android-37` 与 `android-37.0`。
- 每轮 Android 或 Apple 源码修改完成并通过相应验证后，执行两端打包脚本生成安装文件 (Android `bash android/scripts/build-macos.sh`、Apple `bash apple/scripts/build.sh`)，作为该轮交付的一部分。交付记录应包含构建号与产物路径。
- 普通 Release 优先使用 `android/signing.properties` 的私钥；缺失时按其他 Fuyao 项目使用本机调试签名，明确标为本地构建，不称为私钥正式签名。普通签名包启用 v1/v2。构建成功不能替代设备导入、预览、导出、分享和视觉验收。
- 文档使用英文及简体中文双语 README 和平行更新日志。区分本次验证与历史记录。

## 版本号与升级规则
- 发布前按[打包规范](guides/BUILD_ZH.md#发布基线校验)核对上一正式回执及同包历史最高 versionCode，执行 Release Lint 和双渠道实包校验。正式发布后核验签名及摘要再同步四项基线，禁止回拨本地计数。
- 本地默认打包签名 Beta（Gradle 的 debug 变体），仅按明确要求或正式发布流程构建 Release。推送到 `main`、`beta`、`beta/**` 或推送 `vY.M.P-beta…` 标签时，GitHub Actions 仅打包可调试的签名 Beta，产物保存在 Actions，不创建 Release。只有正式版本标签 `vY.M.P` 进入发布流程。
- 核对最近正式发布、当前批次、指定目标、冻结与项目特例。声明公开 API，按 [SemVer 2.0.0](https://semver.org/) 校验 `Y.M.P[-预发布][+元数据]`，首段改用年度，首个稳定版确立公开 API。沿用传统 SemVer 的项目以 0.y.z 为初期开发，1.0.0 确立公开 API。新建或获准换年按目标发布日期取 Y，1–5 月取当年末两位，6–12 月取次年末两位。既有 Y 仅明确换年或指定目标才改，换年清零 M、P。破坏兼容须说明影响与迁移方案，确认新年度或保持兼容，不得降作 M/P。
- 三段非负十进制，不补零、不进位。后缀由非空标识以点分隔，仅含 ASCII 字母、数字、连字符，纯数字预发布段禁前导零。三段逐项按数值比较，同版本预发布低于正式，预发布逐段比较，数字按值且低于非数字，其余按 ASCII，同前缀段多者高，忽略元数据。仅无后缀的展示值逐级省略末尾零段，至少保留 Y。已发布内容不可覆盖。
- 按成熟度、累计未发布行为变化、架构与数据兼容性、影响、风险及验证定级，不按数量或标签。每批只升最高一级一次。兼容新增或弃用公开功能升 M，重大内部改进可提议升 M。先给可审查变更、前后版本、依据与影响，获准才 M+1、P 清零。已授权不重问，待批继续授权工作，保持原版，禁改升 P。仅兼容修复在发版或获准升版时自动 P+1。提交、构建、重试及非产品改动不触发升版。
- 发布后未要求发版或升版，修复、开发及提交只推进适用的构建编号。上次正式 Build Train T、序号 r，后续第 k 批（从 1 起，同批只计一次）n=r+k−1。Beta 的 Build Number 拼接 T、标记 9、n。正式版去标记，升 P 沿用 T 和 n（至少 r+1），升 M 字母递增（Z 后 AA），换年数字加一并回到 A，升 M 或换年序号为 n−r+1（至少 1）。
- 按渠道识别标记，不凭数字含 9 判断。Beta 用独立包名后缀 `.beta` 和应用名后缀 ` Beta`，仅替换 Debug 对外名称，保留调试能力、诊断与签名隔离。末版 Beta 和正式版使用同一份业务源码，正式版关闭调试。Android versionCode 后缀对应构建号数字部分（含 Beta 标记 9），同包递增，跨包不强求递增。
- 用项目权威工具同步清单、锁与派生文件，核对新发布标题、日志、提交与标签。项目特例优先，自动化冲突先说明。协议、API、数据、内容与依赖版本独立。交代前后版本或未改、依据与验证。

## 本地提交约定

- 每次完成一轮代码、配置或文档修改后，先执行与改动风险相称的验证，再编写清晰的 commit message 并主动完成本地 Git 提交，无需重复询问。
- 一轮包含多个独立功能或修复时，按可独立审查的逻辑批次拆分提交；commit message 概括实际改动及必要验证结果，不夸大完成状态。
- 只有用户明确要求准备或发布 Release 时，才修改 `README.md`、`README_ZH.md`、各平台 README 和 `CHANGELOG.md`/`CHANGELOG_ZH.md`，编写发布说明、使用 `chore(release)` 提交、创建/移动版本标签、创建 GitHub Release 或上传附件。平时开发状态写入被忽略的 `docs/`，普通功能/修复仍按范围提交。
- 只提交当前任务相关改动，不夹带用户已有的无关改动、凭据、字体二进制、未明确选入 README 的参考照片、APK 或构建缓存。未经明确要求不推送远端。
- 私人设计稿和中间记录不随源码提交，只有本地记录变化时不创建空提交。

## 版本与发布边界

- 历史记录保留原标识。本地构建不代表已发布。Android 和 Apple 共用产品版本和正式 Build Number 基线，保留各自平台的累计计数与签名。
- 两端从 `shared/Version.xcconfig` 读取 MARKETING_VERSION 和发布基线。Android 使用 FuyaoUI 插件与公共关于页，Apple 在签名前写入构建信息。按核验后的正式发布回执更新对应基线。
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
