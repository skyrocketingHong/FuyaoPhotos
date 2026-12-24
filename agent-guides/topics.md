# FuyaoPhotos 专项约定

路径相对仓库根。各节为项目约束，任务跨主题时合并适用。

## 卡片、照片、镜头、元数据、GPS 与字体

- 卡片直接叠加在照片内部，预览与原尺寸导出共用 `CardLayoutEngine` 和 `CardRenderer`。尺寸按短边 859 px 缩放；禁止增加照片边框、用预览截图代替导出、缩小字体或省略长文字。
- 字号默认保持参考样式 100%，提供 80%-180% 独立调节，并始终随照片短边缩放。独立字号不改变卡片宽度，仅在换行内容需要时扩展高度；恢复参考样式回到 100%。
- 缺失 EXIF 字段隐藏，不从示例照片补数据；地点依据照片 GPS 和系统反向地理编码解析；倍率优先明确元数据、用户保存的镜头配置或用户设定的 1× 基准，未知时不硬猜。署名换行优先压缩上下留白，九行及增加一行的常规内容维持 215 × 168 基准卡片。
- 元数据页在文件摘要旁并列 HDR、动态照片和景深可点按标签；景深仅在真实深度/视差成功解码后显示，并直接切换原照片视口，默认显示原片。动态与景深互斥，迟到的播放结束回调不能覆盖景深选择。不能用效果蒙版、过曝图片或示例图冒充景深。两端均使用同一原片视口和原生可选标签。
- 字段“恢复当前/全部”的基线包含已成功解析且未被手动覆盖的照片 GPS 地名；异步地名结果仅在照片身份与编辑版本均未变化时写入，不能因恢复操作把有效解析地名清空。
- 参考混排字体通过 `android/scripts/copy-macos-font.sh` 复制到 assets：SF Compact Rounded 的 wght=500/cv04/cv05/pnum 用于字母、标点及比例数字 1 (不启用 cv09)，SF Mono Medium 仅用于 ASCII 0、2-9；缺失时回退系统 sans-serif-medium (pnum) 与 monospace。字体和原始参考图目录保持 Git 忽略，不纳入源码许可证；用户明确选入 README 的展示素材以 assets/readme/ 白名单为例外。复制 macOS 系统文件时只复制字节，不传播系统文件 flags。

- 默认摄影者仅由设置页保存，单图署名不改全局默认值；导入时 EXIF Artist 优先，设置页可显式应用到当前照片。

- GPS 查询在后台执行；切换照片、手动编辑地点、关闭查询或导出时取消并丢弃旧结果。照片导入和反向地理编码只读取原片 GPS；仅在用户点击地图定位按钮时请求前台位置权限，定位结果不回写照片。导出 GPS 由照片定位保存开关控制，默认关闭；拍摄参数、定位和拍摄时间独立控制。

## 构建计数、打包、签名和 CI

- Android 共享打包插件按 `shared/Version.xcconfig` 的发布基线与 `android/.build-counter` 分配序号。一次 Gradle 调用的各 ABI 和变体共用预约，help、dry-run 不计数，失败不退号。debug 任务输出独立 Beta 包，保留原生调试、BETA 角标和异常报告，Release 不含诊断组件。APK 的 versionName 保存 Build Number，FuyaoUI 统一展示，versionCode 仅作安装顺序检查。

- Apple App target 的计数阶段必须在 Xcode 处理 Info.plist 后、CodeSign 前写入一致的 `CFBundleVersion` 和 `FuyaoBuildTrain`；直接 Build 也自动预约编号。命令行单/双平台脚本通过 `FUYAO_RESERVED_BUILD_NUMBER` 复用已预约编号，不能再加一次。项目中的静态构建号仅是基线；不在构建中改写项目源码、不在签名后修改 App。持久计数器不列为 Xcode 可清理的构建输出。

- GitHub Actions 的 setup-android 显式设置 packages: platform-tools，避免安装已下架的旧 tools 包。

- APK 签名需同时核对 v1/v2 时，用 `apksigner verify --verbose --min-sdk-version 21`；本项目 minSdk=26 的默认验证可能不检查 v1，不能只凭默认 v1=false 判定未签名。该校验参数不改变应用最低版本。

## 文档、许可、仓库资料及 Release

- 中英文 README 末尾保留与其他 Fuyao 项目一致的 AI 辅助开发说明，并附 fenxer/llm-things 的 Vibe PR SVG 梗图链接。

- README 与 NOTICE 保留 Apple 非官方关联、商标和字体许可声明；声明不能表述为字体嵌入或再分发授权，Git 忽略与本地复制也不构成授权。Apple 声明放在 README 的 AI 辅助开发末节之前。

- README 顶部展示现有应用图标，效果展示区区分本应用导出样例与 Apple 发布会参考截图。公开展示素材仅放在 assets/readme/ 白名单中，中英文 README 同步引用相对路径，并保留素材来源与独立权利说明；原文件保留。

- README 使用项目自身的客观说明口吻，不写“用户提供”“按用户要求”等对话过程表述；展示素材注明作品来源即可。围绕功能、使用、构建和必要兼容性说明组织内容，不加入界面和边到边实现讲解、本机交付记录或逐次调参过程；中英文 README 使用半角斜线 `/`，不用全角斜线。

- 首发 changelog 按最终功能整理，不记中间反复调参和修复过程。

- 仓库简介合并中英文，主页指向 Releases，主题标签按实际功能设置。Release 使用营销版本作标签和标题，正文只写正常中英文功能更新，不加入签名来源或测试过程说明；正式标签工作流交付验签后的 Release、Beta 与 SHA256SUMS。GitHub 附件文件名使用版本-构建号，避免括号被自动替换；本地 APK 命名保持原格式。

## PhotoMap、坐标与媒体兼容

- 整合后的 PhotoMap 权威源码位于 `apple/Sources/Features/PhotoMap/`，空间索引位于 `apple/Packages/PhotoMapCore/`；原 Photo Map 目录保留为旧工作区，不把其中未提交内容覆盖回新工程。

- PhotoMap 的 PhotoKit 输入、持久缓存和详情保持原始 WGS84；底图对齐使用独立的 WGS84/GCJ-02 显示索引，查询、聚合分页、热力图和相机范围必须选用同一坐标方案，避免只移动标记。不得凭 iOS/小米品牌猜测原片坐标系，也不得把显示纠偏写回 EXIF。UI 会话保留窗口状态；图库/图片服务共享，取消按消费者隔离。变更权限时先完成共享刷新屏障，再允许重新加载；聚合分页以原始索引跨度推进，点击使用结果所属的视口/年份/版本。

- Apple 客户端已整合照片地图和原生信息卡。媒体兼容性依据源码和验证结果，明确准备 Release 时更新平台 README。远程相册仍属规划。
