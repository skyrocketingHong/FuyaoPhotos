<p align="center"><a href="EXCHANGE.md">English</a> | 简体中文</p>

# Fuyao Photos 交换格式

Apple 和 Android 客户端共用以下版本 1 交换格式。读取方必须明确拒绝不支持的版本，不得静默丢弃资源。

## 照片包（`.fuyaophotos`）

- **扩展名**：`.fuyaophotos`
- **MIME 类型**：`application/vnd.fuyaophotos`
- **Apple UTI**：`ing.fuyaoskyrocket.photos.package`（继承自 `public.data`）

### 二进制结构

文件按顺序紧密排列以下四段，不含填充字节或尾部附加数据：

1. **16 字节魔数**：ASCII `FUYAOPHOTOS` 后接 `00 01 0D 0A 1A`。
2. **4 字节长度**：无符号大端整数，表示 JSON 清单的字节数（`1` 至 `32768`）。
3. **JSON 清单**：UTF-8 编码的 JSON 对象。
4. **原始资源**：原始图片字节紧接原始 MOV 字节。

### 清单字段与安全约束

- `format`：固定为 `"fuyaophotos.live-photo"`
- `version`：固定为 `1`
- `assetIdentifier`：规范 UUID 字符串
- `stillImageTimeUs`：非负微秒时间戳（`0` 至 `60000000`）
- `photo` 与 `movie`：资源描述对象，各自包含：
  - `fileExtension`：`photo` 仅允许 `jpg` 或 `heic`；`movie` 仅允许 `mov`
  - `bytes`：精确字节长度（单个资源上限 512 MiB）
  - `sha256`：64 位小写十六进制哈希（用于检查传输完整性，不是身份签名）

每个包固定包含两个未压缩资源，不含解压路径、目录、符号链接、可执行内容或任意文件名。读取方自行创建私有临时目录和文件名，写入前校验长度，流式核对哈希，失败时清理半成品。

### Apple Live Photo 配对要求

- 图片必须带有 Apple MakerNote tag 17。
- MOV 必须带有相同的 `com.apple.quicktime.content.identifier`（UTF-8 字符串，不带末尾 NUL）以及可识别的 `com.apple.quicktime.still-image-time` 定时轨道。
- `mebx` 键表使用带编号的 key box，而不是带计数前缀的全局 `mdta` 键表。
- Apple 端会先校验图片与视频配对，再通过 photo 与 pairedVideo 写入图库；带原生摄影风格的图片还需要兼容的视频风格数据。

## 镜头配置（`.json`）

每个文件为紧凑的单行 UTF-8 JSON 文本，描述一个 EXIF 机型（上限 128 KiB，最多 64 颗镜头）。参考样例：[lenses-v1.json](../fixtures/lenses-v1.json)。

### 根字段

- `format`：固定为 `"fuyaophotos.lenses"`
- `version`：固定为 `1`
- `device`：卡片显示的产品名称
- `exifModel`：用于匹配原片的原始 EXIF 型号
- `lenses`：镜头对象数组
- `hardwareModel`（可选）：机型级标识（最多 512 字符），不包含序列号或单台设备标识

### 镜头字段

- **必填**：`name`、`facing`（`unspecified`、`back`、`front`、`external`）、`equivalentMin`、`equivalentMax`。
- **可选数值对与上限**：`physicalMin` 和 `physicalMax`、`zoomMin` 和 `zoomMax`，以及单独的数码上限 `digitalZoomMax`。所有数值必须有限并符合两端 `LensProfile` 约束；缺失值保持留空，导入时不估算补填。
- `stylePrefix`（可选）：不超过 64 字符且不含控制字符的字符串。镜头唯一匹配后，会拼在卡片非空摄影风格名称之前（已有相同前缀时不重复添加；不会凭空生成风格，也不修改原片元数据）。
- `originalMegapixels`（可选）：单位为 MP 的有限 JSON 数字（大于 `0` 且不超过 `1000`，未知时省略或设为 `null`，拒绝数字字符串和布尔值），记录该镜头在官方参数页公布的标称像素数。镜头唯一匹配后，卡片编辑器可显式用该值填充 `IMAGE SIZE`。全局“默认使用镜头像素数”开关（默认关闭）控制导入初值和显式恢复；关闭或无匹配值时，按照片实际 `宽 × 高 ÷ 1,000,000` 计算。切换开关不会覆盖已有卡片文字，也不影响照片尺寸或原片元数据。参考样例：[lenses-v1-with-pixels.json](../fixtures/lenses-v1-with-pixels.json)。
- `id`（可选）：源硬件镜头 ID 字符串（最多 256 字符）。参考样例：[lenses-v1-with-ids.json](../fixtures/lenses-v1-with-ids.json)。

### 导入与本机绑定规则

- 所有可选字段（`stylePrefix`、`originalMegapixels`、`id`、`hardwareModel`）均向前兼容省略它们的 v1 文件。
- 导入时 `id` 和 `hardwareModel` 仅作提示：本地配置 UUID 会重新生成，原有已验证的硬件绑定也会清空。
- **自动绑定**综合检查本机型号、扫描到的镜头朝向、可用焦距标定与一对一唯一性，不会单凭 `id` 选定镜头或强行消歧；`id` 缺失、错误或来自另一平台时，仍可凭已核验的本机硬件参数完成匹配。
- **手动绑定**同样校验真实扫描结果（Apple 使用 AVFoundation，Android 使用 Camera2）、已知朝向与焦距约束以及已有绑定。系统型号无法与产品名自动对应时，可由用户手动指定某组配置属于本机。
- 导入只在草稿中替换规范化 EXIF 型号相同的配置，必要时先弹出应用内确认，点击**保存**后才持久化；原照片元数据不会被改动。
