# FreshUI 展示画廊网页（:freshui:web）

> **模块**：`:freshui:web`（目录 `freshui/web/`，`:freshui` 的子工程，Kotlin Multiplatform `wasmJs` 目标；独立构建，不进 Android AAR）
> **产物**：静态站点（`index.html` + `freshuiGallery.js` + Skiko / 应用 wasm），用 Compose Multiplatform 渲染到浏览器 canvas
> **内容**：FreshUI 组件库的展示画廊 —— App 式五页签（首页 / 图标 / 主题 / 文字 / 设置）与七个组件分组详情页、深浅主题与九档预设及自定义主题色实时切换、普通 / 磨砂 / 玻璃三态材质、中英文切换

---

## 1. 定位与复用口径

`:freshui:web` 不复制任何组件或示例代码，直接把 `:freshui` 的源码放进 wasmJs 编译：

| 来源 | 作用 |
|---|---|
| `freshui/src/main/java` | 组件、主题、动效、图标全部原样参与 wasm 编译（两处例外：`motion/TiltParallax.kt` 为纯 Android 重力传感器视差且用 JVM `@Volatile`，`theme/Fonts.kt` 由 `compat/.../theme/WebFonts.kt` 同名替换，wasm 侧排除） |
| `freshui/src/debug/java` | 七组陈列（`BasicControlsGallery` / `FormGallery` / `OverlaySheetGallery` / `OverlayMenuGallery` / `CardGallery` / `MotionGallery` / `LiquidGlassShowcase`）原样复用，Android Studio 预览与网页画廊共用同一份陈列源码 |
| `freshui/web/src/wasmJsMain/kotlin/web/` | 画廊页面自身：App 式外壳（顶栏、宽屏左侧 rail、紧凑屏底部胶囊导航）、五页签与分组详情页、主题 / 主题色 / 语言状态（只消费 FreshUI 公开组件与 token） |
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

图标页的 FreshIcons 目录 `web/GalleryIcons.kt` 同样由脚本生成（wasm 侧无法反射枚举 `FreshIcons` 常量），`FreshIcons` 增删图标后重跑：

```bash
python freshui/web/tools/gen_gallery_icons.py
```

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
| `Main.kt` | `main()` 入口（`ComposeViewport`）、`GalleryApp`（首帧前取回 MiSans 字体字节、主题模式 + 主题色 + 三态材质状态 → `FreshTheme` / `LocalMaterialMode`、首帧后撤加载占位）、`GalleryScaffold`（仿 miuix 示例的 App 式外壳：宽屏 ≥ 800dp 左侧常驻 `GalleryRail` + 居中的 430dp 内容列；紧凑屏单列内容 + 底部 `GalleryBottomChrome`；页签切换走 `CrossPages`，分组详情走 `PageOverlayTransition` 覆盖层转场；`detailStack` 详情栈与各页签滚动位保留）、`GalleryTabHost` |
| `GalleryFont.kt` | `GalleryFont.preload()` 取同源 `fonts/misans/` 三个字重的字节，`loadFontFamily()` 装配成 MiSans `FontFamily` 供 `WebFonts.kt` 的 `FreshSans` 使用 |
| `GalleryData.kt` | `GalleryThemeMode`（跟随系统 / 浅色 / 深色）、`GalleryTab` 五页签（首页 / 图标 / 主题 / 文字 / 设置）、`GalleryGroup` 七个组件分组（标题、描述、图标与 `content`，直接调用各 Gallery 函数）、`tr(zh, en)` 文案辅助 |
| `GalleryChrome.kt` | `BrandMark`、`GalleryPageScaffold`（内容列挂 `hazeSource` 并滚到顶栏下方 + 顶栏叠其上）、`GalleryTopBar`（64dp 居中标题 + 内容滚入时渐进模糊 + 详情页玻璃返回圆钮）、`GalleryRail`（宽屏 96dp 左侧导航栏）、`GalleryBottomChrome` / `GalleryBottomBar` / `GalleryBottomScrim`（底栏五胶囊 + 渐变遮罩 + 顶余量） |
| `GalleryPages.kt` | `HomePage`（内联基础控件陈列 + 「组件分组」`SettingsCardwithIcon` 导航卡）、`GroupDetailPage`（返回圆钮 + 复用 `src/debug` 陈列正文）、`IconPage`（FreshIcons 首字母分组四列网格）、`ThemePage`（浅 / 深预览卡、跟随系统、九档主题色色板、自定义主题色 `AccentSpec.Custom` 种子色板、颜色 token 列表）、`TextStylePage`（FreshTextTokens 分组样例）、`SettingsPage`（语言切换、关于头卡、技术栈与字体署名） |
| `GalleryIcons.kt` | 图标页的 FreshIcons 目录（114 项），由 `tools/gen_gallery_icons.py` 从 `FreshIcons.kt` 生成，不要手改 |

排版口径：

- **App 式五页签**（同 miuix 示例 `example/shared`）：首页内联演示 + 分组导航行推入详情页，图标 / 主题 /
  文字 / 设置各占一个顶层页签；顶栏叠在内容之上（高 64dp，居中标题 `freshTextStyles.topBarTitle`，
  内容首项从「顶栏 + 18dp」开始并滚到顶栏下方），滚动时做库一贯的渐进模糊（见交互说明）；
- **宽度**：内容列上限 430dp（贴近 App 402dp 手机设计稿），宽屏两侧留白居中；弹卡 / 菜单 / 待办卡 /
  底栏等组件按手机宽度呈现；
- **间距**：横向页边距走 `PageHorizontalSpacing`（12dp），组间走 `SettingsSectionSpacing`（18dp），
  卡片内 / 卡间节奏由 `CardSection` 与各组件自带规格决定。

交互说明：

- **主题 / 主题色**：`FreshTheme(darkTheme, accent)` 驱动全部组件；主题页色板直接使用库内
  `ColorSwatchCard`，九档预设取 `ThemeAccent.entries`，自定义种子色板演示 `AccentSpec.Custom` 全派生
  （唯一直接读 `primary` 的「主题色选择器」场景）；浅 / 深预览卡与「跟随系统」开关控制
  `GalleryThemeMode`（默认浅色）；
- **语言**：`WebResources.language` 是 Compose 状态，设置页 `RowChoiceCard` 切换后页面自有文案与库内
  `stringResource` 文案一起重组；
- **页面切换（库一贯做法）**：页签之间走 `CrossPages` + `Motion.PageJumpCross`（旧页原位沉退、
  新页延迟后浮入）；分组详情走 `PageOverlayTransition`（覆盖页右缘滑入 + 底层视差让位 + 压暗遮罩 +
  转场期左缘圆角），覆盖层盖住底栏、底栏留在下层页面世界里不卸载；宽屏 rail 常驻；
- **底栏**：紧凑屏 `GalleryBottomChrome` = 渐变遮罩（高 `LocalNavigationBarHeight + NavReserve +
  GradientOverhang`，同 App `BottomFadeScrim`）+ `BottomNavBar` 五胶囊（顶部留 `NavBarTransitionHeadroom`，
  `zIndex` 压在最上）；胶囊材质随全局三态材质切换；
- **顶栏**：叠在内容之上、内容滚入顶栏下方时做渐进模糊（`topBarBlurProgress` +
  `TopBarBlurFadeDistance`，`hazeTopBarStyle(opacity)`，`Modifier.topBarBlurOverhang()`，不叠实色 / 渐变
  遮罩，不受材质模式门控，静止在顶部不挂 Haze）；详情页返回圆钮走 `glassSurface(hazeState)` 按有效材质
  出底 + Q 弹按压 / 液态形变；
- **首屏归位**：陈列里的 `BottomTextFieldCard` 首次组合会主动请求焦点，可能把外层滚动容器带离顶部，`GalleryScaffold` 在首轮聚焦落定后把各页签滚动位 `scrollTo(0)`；
- **材质模式**：根部 `LocalMaterialMode provides materialMode` 默认磨砂（同宿主 App 默认），主题页「材质」可在普通 / 磨砂 / 玻璃三态间切换；每页内容列挂 `hazeSource(pageHazeState)`（底色画进源内侧，顶栏与底栏共用），底部 `BottomNavBar` 消费同一状态（普通材质传 null），切到磨砂 / 玻璃时胶囊与顶栏返回圆钮实时出材质；「液态玻璃」分组的三态材质样例各自用局部 `LocalMaterialMode` + 独立 `HazeState` 采样彩色底纹并排对照（静态预览无采样源时退化为普通）。
