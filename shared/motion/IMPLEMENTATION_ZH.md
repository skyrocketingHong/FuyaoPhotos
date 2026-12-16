<p align="center"><a href="IMPLEMENTATION.md">English</a> | 简体中文</p>

# 原生动效、导航与外观实现

本文记录 Android 与 Apple 客户端共用的上游视觉实现、跨平台照片转场契约与验证边界。

## 上游实现

| 功能 | 实现与来源 |
| --- | --- |
| Android 离场消散 | 换图和删除镜头行直接使用 [Nagram](https://github.com/NextAlone/Nagram/tree/b8db62a65e1e4dee34d92bff412548ef628ddb06) 原始 `thanos_vertex.glsl` 和 `thanos_fragment.glsl`，通过从 `ThanosEffect.java` 移植的 TextureView / EGL 宿主驱动。GPU transform feedback 在两份 28 字节布局缓冲区之间更新粒子 UV、位置、速度和寿命，保留原公式、密度缩放、随机寿命与照片模式参数。 |
| Apple 离场消散 | 换图和删除镜头行直接使用 [Nagram-iOS](https://github.com/NextAlone/Nagram-iOS/tree/5b72e0fb7dcbc762568f567c823485e42d32e4d7) 原始 `DustEffectShaders.metal`、`loki.metal` 和 `loki_header.metal`，托管在 iOS、iPadOS、macOS 共用的 `MTKView` 宿主中（替代 Telegram 应用专属的 MetalEngine 桥接）。计算和实例化四边形 shader 保持原样，精确分派线程避免初始化越界。 |
| 关闭照片后汇聚 | 独立的 Fuyao 实现将当前照片散开，再汇聚成原生导入卡片的真实捕获画面（Android 用 OpenGL ES 3 实例化四边形，Apple 用独立 Metal 四边形管线）。这组解析式 shader 不会替换或改动固定版本的上游消散 shader。 |
| Android 液态底栏 | 直接依赖 Kyant Backdrop 1.0.6 与 Shapes 1.2.0，并移植官方 [AndroidLiquidGlass catalog](https://github.com/Kyant0/AndroidLiquidGlass/tree/1.0.6/catalog/src/main/java/com/kyant/backdrop/catalog) 组件，通过上游库完成透镜折射、模糊和背景组合。 |
| MD3 模糊与主题 | 原生 Material 3 底栏独立复用同一套 Backdrop 模糊，不受液态底栏开关影响。Material Color Utilities 5.0.1 生成全套 HCT 色彩角色，并在独立主题分组中提供外观、壁纸或自定义种子、调色板、色彩规范、对比度、纯黑、底栏材质与返回转场控制。 |
| 设置与返回转场 | 设置容器变换参考 FlClash 的 [OpenContainer](https://github.com/chen08209/FlClash/blob/4b59eca853778d4e7be3de26589252889c899bc5/lib/widgets/open_container.dart)；主题与材质控件参考 [IntentX](https://github.com/wxxsfxyzm/IntentX/tree/5870f2f849c4b17518444518f9bc8a8f7e2972e7) 和 [AppMarket](https://github.com/YXBwbWFya2V0/AppMarket/tree/af34ee9c3b3c8794b27536ae680f4dc3f335f9a9)。手势进度与取消恢复完全由 Navigation Compose 驱动，不使用 `ApplicationInfo` 私有反射。 |

Telegram Desktop（`d8594c011756265de4385408540bd9f7c787a003`）的 Qt 粒子实现仍保留作参考。Apple 各平台共用消散渲染器与独立的 Fuyao 汇聚渲染器；早期的粗块 Canvas 近似动画和按名称猜测色彩空间的逻辑已移除。

## 照片与状态边界

- **会话归属与清理**：卡片、元数据和色彩页面均提供关闭按钮，有未保存改动时保留放弃确认。关闭只清理拥有数据的私有编辑会话，不动原片和已导出文件。换图时会先解码出可用的新预览，再提交替换并触发旧图离场；取消或准备失败时保留原有会话与元数据草稿。
- **独立 SDR 快照**：粒子动画基于独立 SDR 副本运行，不会扁平化原生 HDR 显示和导出资源。缩放、平移、景深效果及信息卡叠层都会保留；在 GPU 渲染出首帧之前继续显示旧图，真实数据操作也不会等待动画播完。遇到减少动态效果、退到后台、页面销毁或超时，立即释放视觉资源。Android 在 Activity 重建后将替换事件路由给当前界面，迟到的元数据保存无法恢复已丢弃草稿。
- **Apple 事件所有权**：离场事件携带捕获拥有者、单次消费票据与单调时钟绝对期限。关闭操作显式传入捕获拥有者，换图则从有效捕获来源中挑选。只有当前选中且可见的照片页才能注册捕获并消费事件；切换根 Tab 会同步取消视觉事件，切回保留的 Tab 不会重放旧动画，同一副本最多创建一次原生渲染器。多窗口交互作为独立设备验收项保留。
- **背景采样与安全边距**：各安全背景层分别注册优先级和坐标，只采样 SDR 氛围底图和普通控件列表。元数据和色值列表可滚至底栏后方，靠内容留白确保末项可点；固定照片、像素摘要与选项滚轮保持在底栏上方，安全边距只消费一次。

## 关闭照片后汇聚到占位卡片

关闭照片时会先发出视觉请求，随即执行真实会话清理；准备目标期间保持源图快照可见。目标固定为发起关闭所在页面（卡片、元数据或色彩）的原生导入卡片，不会因为共享会话的数据归属不同而跳到其他页。

### 目标卡片捕获

- **Android**：将正常 `PhotoImportCard` 的绘制记录到 `GraphicsLayer`，在可用帧完成后获取纹理和根坐标边界（等待 `busy == false`，避免截到清理中的临时加载态）。卡片在暂停最终显示之前完成记录，不会截取零透明度或禁用态。元数据页在稳定视口注册可见位图，通过布局回调更新几何；硬件位图会先独立复制再交给软件画布，不改动原图。
- **Apple**：在隐藏的原生捕获宿主中渲染与实时页面一致的 `PhotoImportForm`。共用外观修饰器只复制公开可写属性（配色、语言、动态字号、显示缩放及 macOS 控件活跃状态），不覆盖整份 SwiftUI 环境；对比度和减少透明度从原生宿主继承并参与失效检测。通过 Accelerate 批量像素差分与八连通泛洪对比原生空 `Form`，精准定位含原生内边距和圆角的真实分区表面（无需手绘矩形），再从全分辨率原图裁剪——即使在未优化的 Debug 构建中也能按期完成。返回结果必须与当前请求、捕获尝试、外观及实际内容边界一致；待就绪期间外观变化会在原期限内重捕，已就绪目标遇外观变化则作废。隐藏按钮保持启用外观，但通过动作守卫、快捷键、焦点、命中和辅助功能阻止误触。

### 解析式时序与 Shader 契约

两端共用同一套确定性参数：

- **时间预算**：总过渡时长 `880 ms`，目标捕获期限 `650 ms`，请求总寿命 `2400 ms`。
- **粒子网格**：从 3 个逻辑单位起步，上限 `24000` 个粒子。
- **运动与混合曲线**：
  - 散开阶段在 `t = 0...0.22` 按 `cubic-bezier(0.23, 1, 0.32, 1)` 达到峰值。
  - 汇聚位移在 `t = 0.22...0.90` 按 `cubic-bezier(0.77, 0, 0.175, 1)` 先加速再柔和落定，同时散开量按 `1 - travel` 收回。
  - 源纹理与预乘 Alpha 目标纹理在 `t = 0.35...0.88` 沿同一汇聚曲线混合。
  - 粒子单元尺寸在源、目标几何间插值，途中乘以 `1 - 0.55 * scatter` 收缩。
- **精度与定格**：CPU 每帧反解一次 Bezier 时间坐标并把权重传给 shader。`t = 0` 时与源图完全一致；`t = 0.90` 起目标位置、纹理与单元尺寸锁死，最后 `88 ms` 保持静止。端点顶点由 UV 直接映射到对应矩形，避免粒子中心相减引入浮点误差。

### 交还与取消

- 交还完成前隐藏目标原生卡片的输入与辅助功能。Android 上 `focusProperties` 必须放在 `focusGroup` 之前，确保 `onEnter` 在组边界拦住焦点。
- Android 用单个绘制开关在源副本、GPU 视图与固定目标桥接图之间切换。`SurfaceTexture` 收到终帧 EGL presentation timestamp 后，先绘制桥接图再停止 GPU；实时原生卡片记录完新层并核对请求、拥有者、边界与外观无误后，在同一绘制帧替换桥接图，防止半透明像素叠加两次。
- Apple 在同一主线程无动画事务中撤掉 GPU 副本并显示原生卡片。两端都不叠加第二次淡入。
- 键盘收起带来的画布高度变化只会更新视口，不会直接中止动画；遇到目标真实重排、用户取消、新导入、退到后台、减少动态效果、捕获或渲染失败、超时等情况，直接回退到原生占位界面。导航和选片导入入口（含权限与照片包路径）同步取消当前动画，旧代次和旧捕获尝试不能影响新请求。

## 共用参数、测试与许可

- `shared/motion/tokens.json` 与 `scripts/generate-motion-tokens.py` 维护通用控件时长、快照上限及 Fuyao 汇聚契约，两端构建脚本都会校验生成的 Kotlin 和 Swift 常量。
- **自动化测试覆盖**：
  - 源码哈希测试核对未改动的上游消散 shader。
  - 汇聚测试以 `reassembly-progress.json` 高精度样本配合密集进度检查，验证位移单调性、散开边界、加减速、落定速度、静止终态、网格上限、旧请求和超时。
  - Apple 测试覆盖离屏 Metal 初始化、边界更新、寿命、图像方向与 Alpha（无 Metal 设备时明确跳过 GPU 用例）。
  - Android 设备测试覆盖 ES 3 端点回读（矩形位置、纹理方向、预乘 Alpha）与硬件位图快照；编译这些测试不代表已经执行 Android GPU 渲染。
  - 既有源像素解码与替换安全性回归继续保留。自动色值保留原始浮点分量，显式色彩空间从同一样本转换，仅 8 位 RGB 和 HEX 执行裁剪。
  - 专用 `apple/scripts/test-photo-departure-integration.sh` 默认采用 `-Onone`，在隐藏宿主中挂载真实导入页、离场叠层与渲染器，使用替身业务会话并手动驱动 GPU——在此到达终帧不能替代 iPhone 自动帧调度和视觉验收。
- **许可声明**：粒子 shader 许可位于 `LICENSES/`；Android 导航版本、作者、移植说明与许可位于 `third_party/AndroidNavigation/` 并随 APK 打包。真机视觉观感、Android GPU 运行表现、手势、辅助功能和帧率节奏均作为独立真机验收项。
