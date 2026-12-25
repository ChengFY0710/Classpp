# FreshUI 展示画廊网页（:freshui:web）

> **模块**：`:freshui:web`（目录 `freshui/web/`，`:freshui` 的子工程，Kotlin Multiplatform `wasmJs` 目标；独立构建，不进 Android AAR）
> **产物**：静态站点（`index.html` + `freshuiGallery.js` + Skiko / 应用 wasm），用 Compose Multiplatform 渲染到浏览器 canvas
> **内容**：FreshUI 组件库的展示画廊 —— 品牌标题、六个分组的完整陈列、深浅主题与九档主题色实时切换、中英文切换

---

## 1. 定位与复用口径

`:freshui:web` 不复制任何组件或示例代码，直接把 `:freshui` 的源码放进 wasmJs 编译：

| 来源 | 作用 |
|---|---|
| `freshui/src/main/java` | 组件、主题、动效、图标全部原样参与 wasm 编译（两处例外：`motion/TiltParallax.kt` 为纯 Android 重力传感器视差且用 JVM `@Volatile`，`theme/Fonts.kt` 由 `compat/.../theme/WebFonts.kt` 同名替换，wasm 侧排除） |
| `freshui/src/debug/java` | 六组陈列（`BasicControlsGallery` / `FormGallery` / `OverlaySheetGallery` / `OverlayMenuGallery` / `CardGallery` / `LiquidGlassShowcase`）原样复用，Android Studio 预览与网页画廊共用同一份陈列源码 |
| `freshui/web/src/wasmJsMain/kotlin/web/` | 画廊页面自身：壳、侧栏 / 顶栏导航、主题与主题色切换、中英切换（只消费 FreshUI 公开组件与 token） |
| `freshui/web/src/wasmJsMain/kotlin/compat/` | Android 专属 API 的最小 Web 兼容层（见第 3 节） |
| `freshui/web/src/wasmJsMain/kotlin/generated/` | `tools/gen_web_resources.py` 从 `freshui/src/main/res` 生成的 `R` / 文案表 / 字体字节，不要手改 |

`kotlin-js-store/wasm/yarn.lock` 是 Kotlin/Wasm 工具链（Skiko、kotlinx-datetime 的 npm 包）的锁文件，随仓库保留。

---

## 2. 构建与本地预览

```bash
# 生产构建：产出静态站点到 freshui/web/build/dist/wasmJs/productionExecutable/
./gradlew :freshui:web:wasmJsBrowserDistribution

# 本地静态托管（任意静态服务器均可，wasm 需以 application/wasm 提供）
python -m http.server 8765 --bind 127.0.0.1 \
  --directory freshui/web/build/dist/wasmJs/productionExecutable
# 打开 http://127.0.0.1:8765/

# 开发模式（Gradle 内置 dev server，改代码自动重编译）
./gradlew :freshui:web:wasmJsBrowserDevelopmentRun
```

首次构建会由 Kotlin Gradle 插件自动下载 Node.js、Yarn 与 Binaryen（wasm-opt）到 `GRADLE_USER_HOME`，并在根目录 `build/wasm` 安装 npm 依赖。这些下载源（`nodejs.org`、GitHub releases）的 ivy 仓库已在 `settings.gradle.kts` 按模块坐标登记，因此该文件使用 `RepositoriesMode.PREFER_SETTINGS` 而不是 `FAIL_ON_PROJECT_REPOS`（后者会把 Kotlin/Wasm 工具链在解析期临时挂载的下载仓库直接拦成构建失败）。

---

## 3. Web 兼容层（`src/wasmJsMain/kotlin/compat/`）

`:freshui` 是 Android 库，少量源码碰到 Android/JVM 专属 API。兼容层只做「让同一份源码编译通过 + 语义合理退化」，不改组件行为：

| 兼容文件 | 承接的 Android / JVM API | Web 端行为 |
|---|---|---|
| `com/fangyi/freshui/R.kt`（生成） | `R.string.*`（46 键）、`R.font.*` | 数字资源 id，对应 `WebResources` 文案表与字体字节 |
| `androidx/compose/ui/res/WebStringResource.kt` | `stringResource(id)` | 读 `WebResources` 的 zh / en 文案表，随语言状态重组 |
| `androidx/compose/ui/text/font/WebFont.kt` | `Font(resId, weight)` | 用 `LoadedFont` 加载打包进来的思源宋体 Heavy 子集（base64 生成） |
| `com/fangyi/freshui/theme/WebFonts.kt` | 库内 `theme/Fonts.kt` 的字族声明 | `SerifDisplay` 同思源宋体子集；`FreshSans` 换成 MiSans 字族（字节由 `GalleryFont` 首帧前取回） |
| `androidx/compose/ui/tooling/preview/Preview.kt` | `@Preview`（tooling 注解） | 同名注解占位，让 `FreshShowcase.kt` 等原样编译 |
| `androidx/activity/compose/WebBackHandler.kt` | `BackHandler`、`LocalOnBackPressedDispatcherOwner` | 浏览器无系统返回键：空实现，默认值 null |
| `android/os/WebOs.kt` | `Build.VERSION.SDK_INT`、`SystemClock.uptimeMillis()` | `SDK_INT = 34`（走模糊 / 玻璃能力分支），单调时钟毫秒 |
| `android/content/WebContext.kt`、`android/content/res/Configuration.kt` | `Context`、`ContentResolver`、`SharedPreferences`、`Configuration` | 内存占位 / 无传感器 / `screenHeightDp = 900` 兜底 |
| `androidx/compose/ui/platform/WebPlatformLocals.kt` | `LocalContext`、`LocalView`、`LocalConfiguration` | 最小默认值；`LocalView` 读机身圆角恒为 null（回退 24dp） |
| `android/view/WebView.kt`、`android/hardware/WebSensors.kt` | 机身圆角、`SensorManager` 等 | 圆角恒 null、无可用传感器（`TiltParallax` 本就兼容无传感器设备） |
| `android/provider/WebSettings.kt`、`android/animation/WebValueAnimator.kt` | `Settings.Global`、`ValueAnimator.areAnimatorsEnabled()` | 系统动画恒视为开启 |
| `androidx/compose/foundation/layout/WebWindowInsets.kt` | `isImeVisible`、`imeAnimationTarget`、`statusBarsIgnoringVisibility`、`navigationBarsIgnoringVisibility` | 输入法恒不可见、系统栏 inset 恒 0 |
| `androidx/annotation/WebAnnotations.kt` | `@StringRes` | 仅 Lint 用的注解占位 |
| `kotlinx/coroutines/android/WebAwaitFrame.kt` | `awaitFrame()` | 转发到 Compose `withFrameNanos` |
| `java/util/WebCalendar.kt`、`java/io/WebFile.kt`、`java/lang/WebLang.kt` | `Calendar` / `GregorianCalendar`、`File`、`System`、`Math` | 最小日历（UTC 今天 + 闰年）、`File` 类型占位、墙上时钟 / 恒 0 身份哈希 / `toRadians`·`toDegrees`·`cbrt` |
| `coil3/compose/WebAsyncImage.kt` | `coil3.compose.AsyncImage` | 待发送图片在浏览器端无本地 `File` 模型，保留同签名透明占位 |

为配合非 JVM 目标，`:freshui` 源码只做了三处零行为变化的显式导入：`theme/AccentSpec.kt` 的 `import java.lang.Math`、`motion/Overscroll.kt` 与 `motion/SharePointerInput.kt` 的 `import java.lang.System`（JVM 下 `java.lang.*` 默认导入，显式写出让同一份源码在 wasm 侧落到兼容层）。另外 `src/debug/.../OverlayGallery.kt` 给两张菜单卡陈列传了 `maxHeight = 320.dp`：菜单内容自带 `verticalScroll`，陈列页外层也是纵向滚动容器，需要有限的最大高度，Android Studio 预览与网页画廊同理。

---

## 4. 资源、文案与字体

`freshui/src/main/res` 的文案或展示字体改动后，重跑生成脚本并提交 `generated/` 的更新：

```bash
python freshui/web/tools/gen_web_resources.py
```

- 读取 `values/strings.xml` 与 `values-en/strings.xml`（校验两边键一致）→ `WebResources` 的 zh / en 映射与 `R.string.*` 常量；
- 读取 `font/source_han_serif_heavy_subset.otf` → `WebFontData.serifSubsetBase64`。

**默认字体 MiSans**：Compose Web 用 Skia 画布自绘文字，读不到浏览器本地安装的 MiSans，而且 Skia 自带 Roboto 作为默认字体——只靠字体回退表会让中文走回退、英文与数字仍留在 Roboto。因此 FreshUI 的文字 token（`FreshTextTokens`）与 `Typography` 15 个槽位都显式引用内部字族 `FreshSans`：Android 端它是 `FontFamily.Default`（行为不变），Web 端由被排除的库文件 `theme/Fonts.kt` 的替代实现 `compat/com/fangyi/freshui/theme/WebFonts.kt` 指向 MiSans 字族（展示衬线 `SerifDisplay` 与等宽代码字族保持原样）。画廊把 MiSans 官方字体按展示用字子集化（Regular / Medium / Semibold，每个字重约 170 KB）后自托管在 `freshui/web/src/wasmJsMain/resources/fonts/misans/`（原始字体不入库，许可与说明见 `resources/fonts/LICENSE-MiSans.txt`）；`GalleryFont.preload()` 在首帧前取回三个字重的字节，`index.html` 的 `@font-face` 让加载占位也使用同一套子集，页脚按许可要求标注「界面字体：MiSans（小米）」。子集只覆盖画廊现有文案，改动画廊文案（新增汉字）后需要重跑子集脚本，缺字会回退 Noto Sans SC：

```bash
# 参数为小米官方 MiSans 字体目录（含 MiSans-Regular.ttf / MiSans-Medium.ttf / MiSans-Semibold.ttf）
python freshui/web/tools/gen_misans_fonts.py <MiSans 字体目录>
```

脚本自动扫描 `strings.xml`、Kotlin 字符串字面量与 `index.html` 收集用字，再拼上 ASCII / 常用标点等基础字符集，产物直接覆盖 `resources/fonts/misans/`。

**中文回退字体**：Compose Web 默认按 `ComposeViewportConfiguration.fontFallbackUrl`（默认 `https://fonts.gstatic.com/s/`）在线下载 Noto 回退字体分片，受限网络下中文会显示为方框、且首屏要等远端分片。本页把 `fontFallbackUrl` 改为同源相对路径 `fonts/`，Noto Sans SC（OFL 1.1）的 97 个可用 woff2 分片（约 2.4 MB，许可见 `resources/fonts/LICENSE-NotoSansSC.txt`）随站点静态资源一起打包在 `freshui/web/src/wasmJsMain/resources/fonts/notosanssc/v40/`，MiSans 子集缺字与用户输入都从本站加载。需要重新拉取时运行：

```bash
python freshui/web/tools/fetch_fallback_fonts.py
```

---

## 5. 页面结构（`kotlin/web/`）

| 文件 | 内容 |
|---|---|
| `Main.kt` | `main()` 入口（`ComposeViewport`）、`GalleryApp`（首帧前取回 MiSans 字体字节、深浅主题 + 主题色状态 → `FreshTheme`、首帧后撤加载占位）、`GalleryScaffold`（宽屏 ≥ 800dp 左侧 284dp 侧栏 + 右侧居中的 430dp 手机宽内容列；窄屏顶栏 + 单列滚动；滚动定位与当前分组高亮）、`GalleryContent` |
| `GalleryFont.kt` | `GalleryFont.preload()` 取同源 `fonts/misans/` 三个字重的字节，`loadFontFamily()` 装配成 MiSans `FontFamily` 供 `WebFonts.kt` 的 `FreshSans` 使用 |
| `GalleryData.kt` | 六个分组的标题、图标与 `content`（直接调用各 Gallery 函数），`tr(zh, en)` 文案辅助 |
| `GalleryChrome.kt` | `BrandMark`、`GallerySidebar`（分组导航 + 用 `SettingsCard` / `ColorSwatchCard` / `RowChoiceCard` 承载深色模式 / 主题色 / 语言）、`MobileHeader`、`AccentSwatches`、`LanguageToggle` |
| `GalleryContent.kt` | `GalleryHero`（品牌标题）、`CategoryHeader`、`GalleryFooter` |

排版口径：

- **极简陈列**：不堆统计数字、长简介、分组摘要与小节说明，只保留品牌标题、分组标题与小节标题；
  组件直接摆在页面背景上（与 App 设置页 / 浮层一致），共享陈列骨架 `ShowcaseScaffold` 直接复用
  `CardSection` 的分组节奏，不再套统一展示卡；
- **宽度**：内容列上限 430dp（贴近 App 402dp 手机设计稿），宽屏两侧留白居中；弹卡 / 菜单 / 待办卡 /
  底栏等组件按手机宽度呈现；
- **间距**：横向页边距走 `PageHorizontalSpacing`（12dp），组间走 `SettingsSectionSpacing`（18dp），
  分组间 32dp 区块间距，卡片内 / 卡间节奏由 `CardSection` 与各组件自带规格决定。

交互说明：

- **主题 / 主题色**：`FreshTheme(darkTheme, accent)` 驱动全部组件；侧栏色板直接使用库内
  `ColorSwatchCard`，九档预设取 `ThemeAccent.entries`（唯一直接读 `primary` 的「主题色选择器」场景）；
- **语言**：`WebResources.language` 是 Compose 状态，切换后页面自有文案与库内 `stringResource` 文案一起重组；
- **导航**：各分组在滚动内容中的纵坐标由 `onGloballyPositioned` 记录，点击侧栏 / 胶囊时 `animateScrollTo` 定位；`activeId` 随滚动位置变化高亮当前分组；
- **首屏归位**：陈列里的 `BottomTextFieldCard` 首次组合会主动请求焦点，可能把外层滚动容器带离顶部，`GalleryScaffold` 在首轮聚焦落定后执行一次 `scrollTo(0)`；
- **材质模式**：画廊用 `LocalMaterialMode provides MaterialMode.Plain`，浮层示例走不透明卡面回退（与宿主普通材质一致），「液态玻璃」分组展示的是自绘高光层与形变量级。
