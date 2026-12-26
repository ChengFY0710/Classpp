# FreshUI 组件库 API 规范

> **状态**：当前生效（首批提供方 `:freshui`，消费方 `:app`）
> **适用范围**：`freshui/src/main/java/com/fangyi/freshui/{component,effect,motion,theme}/**` 下新增或修改的 `public` API，以及宿主对它们的调用点
> **自动守卫**：`ColorUsageRulesTest` / `FontUsageRulesTest`（令牌）+ `FreshBoundaryTest`（边界 + 库内零 drawable，2026-12-01 随图标集收口落地）+ `FreshIconsTest`（图标集形态）+ `ShowcaseCoverageTest`（预览覆盖，2026-12-01 随批次 5 落地）+ `DocBaselineTest`（文档基线数字与源码实测同步）
> **相关**：`docs/AGENTS.md`、`docs/颜色使用规范.md`、`docs/字体使用规范.md`、`docs/间距使用规范.md`

本规范只约束**库对外暴露的形状**。库内部实现（`internal` 函数、私有常量）按模块内习惯写，不受此限。

---

## 0. 十条规则速查

| # | 规则 | 判定方式 |
|---|---|---|
| 1 | `modifier: Modifier = Modifier` 是第一个可选参数 | 必填参数全部排在它之前；尾随 `content` lambda 除外 |
| 2 | 组件默认无状态 | 业务值不写进 `remember { mutableStateOf }`；状态与回调由调用方持有 |
| 3 | 不接收 `@DrawableRes Int` | 图标走 `ImageVector` 或 `(@Composable () -> Unit)?` 槽位 |
| 4 | 不接收数据模型 | 不收 `Todo` / `CourseEntry` / `RepeatRule` / `IsoDate`，只收基本类型与已格式化字符串 |
| 5 | 字号只走 `FreshTextTokens` | 不暴露 `fontSize: TextUnit` |
| 6 | `public` + KDoc；实现细节 `internal` | 跨模块边界后 `internal` 对宿主不可见，编译器会拦 |
| 7 | 每个 `public` 组件配预览 | 集中在 `freshui/src/debug/.../showcase/`，深浅各一 |
| 8 | 命名统一 Fresh | 门面叫 `FreshTheme` / `freshColors` / `FreshTextTokens`；不再新增 `Classpp*` 符号（`Fresh` 前缀只留给门面与图标集，业务组件用语义名） |
| 9 | 文案：自有文案随库 res，跨层共用一律参数化 | 库里不出现 5 个共享键（见 §3） |
| 10 | 动画参数走 motion token | 不写 `tween(300)` / `durationMillis = 300` 字面量 |

---

## 1. 形状规则

### 1.1 参数顺序

```kotlin
@Composable
fun ExampleCard(
    title: String,                        // 必填在前
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,        // 第一个可选参数
    subtitle: String? = null,             // 其余可选
    content: @Composable ColumnScope.() -> Unit,   // 尾随 lambda 放最后
)
```

必填参数**不得**排在 `modifier` 之后：那会逼迫调用方写全命名参数，也让「省略 modifier」的
默认用法失效。`BottomNumberSelectCard` 在 Phase 4 按此条调整过顺序（13 处调用点均为命名传参，零改）。

2026-12-14 公开签名收口：`OverlaySheet`（必填 `rightAction` / `onDismiss` 前移、`modifier` 为第一可选参数）、
`WebAddressBar`（必填 `desktopMode` / `onDesktopModeChange` 前移）、`CardSection`（`modifier` 为第一可选参数，
并删除全仓禁止覆盖的 `spacing` / `titleSpacing`）、`BottomTimeSelectCard` / `BottomDateSelectCard` /
`BottomColorSelectCard`（必填 `onConfirm` 前移）、`SheetPill`（补 `modifier`）均已按本条重排。

### 1.2 无状态

组件只负责「把传入状态画出来 + 把交互回调抛出去」。允许的 `remember`：纯视觉的瞬时状态
（按压进度、拖拽偏移、滚轮位置、菜单展开计时），**不含**调用方的业务值。判断标准：这个值
是否需要被持久化、被其他组件读取、或跨重建保持一致——是的话就提到调用方。

### 1.3 图标

- 当前状态：库与宿主都不再持有图标 drawable 资源。图标集 `com.fangyi.freshui.icon.FreshIcons`
  是全仓**唯一图标源**——114 个 `ImageVector` 常量，由 `python tools/gen_fresh_icons.py`
  从 `tools/icons/`（每个图标一份矢量 XML，仓库内唯一可信源）生成：pathData 原样搬入、
  运行时 `PathParser` 解析，`by lazy` 摊薄首帧开销。填充为占位黑色，配色一律走
  `Icon(tint=)`；`GradientTintedIcon` 只取 alpha 作遮罩。
- **新增图标一律进 `FreshIcons`**：把矢量 XML 放进 `tools/icons/`，重跑生成脚本并同步
  `FreshIconsTest` 的数量断言；宿主与库的 `res/drawable` 都不再新增图标资源。
- 库内公开图标参数全部 `ImageVector`（14 个，零 `@DrawableRes`）；位图 / 自定义图标
  （如关于页 PNG Logo）走 `(@Composable (Modifier) -> Unit)?` 槽位
  （`SettingsInfoHeaderCard.iconSlot`，与 `icon` 必须且只能传一个）。
- 库内零 drawable 由 `FreshBoundaryTest.libraryUsesNoDrawableResources` 锁死：
  `@DrawableRes` / `painterResource` / `vectorResource` / `R.drawable` 一律不得出现
  （文案资源 `R.string` 不受限）；`FreshIconsTest` 锁 114 个成员与 JVM 全量解析。
- **框架资源例外**（必须保留为 app drawable，框架 API 只收资源 id）：通知小图标
  `ic_alert` / `ic_calendar_liveupdates` / `ic_note_liveupdates`（`NotificationPoster`）、
  Glance 小组件 `ic_calendar_regular`（`TodayCoursesWidgetContent` 的 `ImageProvider`）、
  自适应启动图标 `ic_launcher_background`。位图资源（`app_logo` / `about_avatar` /
  背景图等）不属于图标，维持现状。

### 1.4 数据模型

库不认识宿主的任何模型。业务卡片（`DayTaskCard`、`NoteCard`、`DateSelectionCard` 等 16 个）留在
`:app` 正是为了守住这条：它们需要 `Todo` / `RepeatRule`，一旦进库，库就必须依赖宿主的数据层。
需要传结构化数据时，在库内定义**纯展示**模型（如 `ChecklistItem`、`GroupCardItem`），字段全部是
`String` / `Color` / `Boolean`。

### 1.5 字号

`fontSize: TextUnit` 不进公开签名，公开组件的字号一律走 `FreshTextTokens`。
（滚轮 `NumberWheel` / `HorizontalNumberWheel` 已收为库内组件，其 `fontSize` 参数不构成公开例外。）

### 1.6 可见性

- 宿主用到的符号必须 `public`（`internal` 跨模块不可见，编译期即报错）；
- 只在库内使用的辅助（`SheetScrollHost`、`LazyImeScrollHost`、`ImeScrollTracker`…）保持 `internal`，
  避免把实现细节固化成 API；
- 公开面收口（2026-12-14）：`theme/Color.kt` 顶层色值 val 全部 `internal`（宿主取色只走
  `colorScheme` / `freshColors`，学期开始日绿字走 `freshColors.correct`）；零引用且仅供库内
  使用的符号（形状 / 间距常量、`ProvideStableWindowInsets`、`PopupMenuContent`、`WheelState` /
  `NumberWheel` / `HorizontalNumberWheel`、`FreshSlider` / `FreshSwitch`、`SheetSearchField`、
  `NoteCardSwipeLayer`、`HazeGlassSurface` / `glassTopEdgeLight` / `hazeCardStyle`、`CrossPage`、
  `pressSelectable` / `pressScaleClickable`、`OffsetOverscrollFactory`、`TiltParallaxState` 的
  采样 / 帧循环 / 暂停方法与若干行为型 `Modifier` 等）统一降为 `internal`；
  `ColorUsageRulesTest` 的直连色值白名单随之清空；
- `freshui/build.gradle.kts` 已启用 `explicitApiWarning()`：新增 public 声明必须显式写可见性与
  返回类型，存量告警清零后再切 strict；
- 公开即要有 KDoc：说清**契约**（手势、焦点、键盘、动效、采样源），而不只是描述外观。

### 1.7 预览

- 位置：`freshui/src/debug/java/com/fangyi/freshui/showcase/`，不进 release AAR；
- 入口：`FreshShowcase.kt`（12 个 `@Preview`，六组分页 × 深浅；第六组「液态玻璃」是
  `LiquidGlassShowcase`，锁指尖光斑 / 边光指向与形变量级——玻璃本体的磨砂与染纱需真机）；
- 规则：每个 `public` 组件至少在一页中出现一次，浅色 / 深色各渲染一遍；预览可用
  `remember`、假数据、裸色值（不在守卫扫描面内）；
- 行为型 API 无视觉，不配预览：`BackHandlerHidesKeyboard`、`Modifier.menuOutsideTapDismiss`、
  `rememberImeVisible`；
- `PopupMenuPopup` 是 `Popup` 窗口，静态预览不渲染窗口内容，视觉由库内 `PopupMenuContent` 代表；
- 以上规则由 `ShowcaseCoverageTest` 守住：`component/` 下每个 public `@Composable` 都必须
  出现在 `src/debug` 的代码里（注释先剥掉，KDoc 里提一句不算），白名单只放上面登记的行为型
  API；反向再查一条——`src/debug` 的 `com.fangyi.freshui.*` import 必须能在 `src/main`
  找到同名声明，防止改名后预览变野指针。

### 1.8 命名

符号与产物层已统一 Fresh：模块 `:freshui`、包 `com.fangyi.freshui.*`、门面 `FreshTheme` /
`freshColors` / `FreshTextTokens`。库尚未发布，无二进制兼容负担，故于 2026-12-01 一次性改名
（124 个 `.kt`、903 行），不留 `@Deprecated` 别名、不做双名并存——两个名字同时存在会让评审
分不清新旧边界，也会让守卫的白名单失效。

组件用语义名（`SettingsCard` / `ChecklistCard`），`Fresh` 前缀只留给门面与图标集（`FreshIcons`）。

### 1.9 文案

- 组件自有文案随库 `res`（当前 46 键，`freshui/src/main/res/values{,-en}/strings.xml`）；
- **跨层共用文案一律参数化**，库内不得出现这 5 个键：
  `R.string.settings_cancel`、`R.string.settings_confirm`、`R.string.edit_confirm`、
  `R.string.edit_delete`、`R.string.sync_syncing`；
- 参数命名沿用组件既有语义（`cancelLabel` / `confirmLabel` / `deleteLabel` / `message`），不再引入
  `confirmText` / `cancelText` 这类同义异名；
- 必填、无默认值：库内一个站内文案都不持有，宿主漏传就该编译失败。
- `FreshBoundaryTest` 额外登记了业务侧另外 12 个键（`date_card_*` / `urgency_*` / `repeat_unit_day` /
  `sync_connected_label` / `todo_time_all_day`）——它们随 C 档组件留在 app，登记是为了防止将来又把
  业务文案搬回库里。守卫同时查 `R.string.<key>` 与 `res` 里的键名定义，改同名资源绕不过去。

### 1.10 动效

动画时长与曲线只从 `freshui/motion` 的 `Motion` 取（`Motion.Overlay` / `Motion.Settle` /
`Motion.PopupExitMillis` …）。库内出现字面量时长时，把新值登记进 `Motion`，而不是就地写死。

液态拖拽（按住鼓起 + 拖动拉伸 + 指尖光斑 + 松手过冲回弹）另成一族，全部登记在同一处：

- 形变与回弹：`Motion.LiquidPressLiftDp`、`LiquidPressReferenceMin/Max`、
  `LiquidStretchRatio`、`LiquidTranslationDamping`、`LiquidMaxScale`、
  `LiquidMaxTranslationDp`、`LiquidPressIn/OutResponse`、`LiquidResidualResponse`、
  `liquidPressSpring()`、`LiquidDragSettleFloat`（以上为标准手感 = 面板档）；软硬滑杆
  另有 `LiquidSoftnessDefault` 与 `LiquidHard*` / `LiquidSoft*` 两端档位（按压鼓起 /
  拉伸比 / 位移阻尼 / 位移与放大渐近上限 / 回弹阻尼比与刚度），中间档由 `motion` 的
  `liquidTuning(softness)` 线性插值；宿主经 `LocalLiquidSoftness`（`State<Float>`，
  0 最硬 .. 1 最软，默认 0.5 = 标准手感，组件只在绘制 / 手势期读 `.value`，连续拖动
  滑杆不触发重组）下发一个稳定状态；
- 宿主接法：`rememberLiquidGlassState()`（`motion`）+ `Modifier.liquidGlassLayer(…,
  contentOffset = …)`（整卡变形，必须有留白外的图层；`contentOffset` 交出手势节点在该
  图层里的偏移，**不传就是绕错点**）+ `Modifier.liquidGlassGesture(…)`（挂在卡片
  **内容区**，不是投影留白；`state` / 不启用时自动不挂）+ `Modifier.glassPressFeedback
  (liquid = …, liquidDeform = …)`（按钮 / 胶囊：放大与高光共用同一条指针探针；
  `liquidDeform = true` 时同一条探针也驱动拖拽形变，宿主另挂 `liquidGlassLayer`）+
  `glassSurface(lightOrigin / spotStrength / spotSpread)`（`effect`，只收纯 lambda）；
- 已接宿主：`PopupMenuCard`（菜单卡）与周数选择弹窗的 `WeekPickerCardShell`
  （app 侧，手势挂周数网格、变形层在投影留白之外，`contentOffset` = 左右 / 顶部留白）；
  胶囊 `ActionRow`（`liquidGlassLayer` + `liquidGlassGesture`）与 `BottomNavBar` 的
  `NavPill`（`liquidGlassLayer` + `glassPressFeedback(liquidDeform = true)`，形变与
  Q弹按压缩放各占一层 graphicsLayer）；
- 拖拽形变采样补偿：弹层卡（玻璃与磨砂）的采样补偿除弹层进出场缩放外还要叠液态形变两轴
  缩放——形变层是卡外 graphicsLayer，不补偿时已渲染的材质层会被每帧缩放（模糊闪烁、背景
  不钉屏）。`PopupGlassCard` 传与 `liquidGlassLayer` 同一个门控过的 `liquid`（退场 /
  非交互期传 null），玻璃（形状跟卡）与磨砂（快照反向缩放 + 扩采）都按
  `glassCompensationScale`（外层缩放 × 形变两轴）反向抵消；玻璃分支 `hazeGlassStyle` 的
  `cornerScale` 用 `rememberGlassCornerScale(blurScale, liquid)` 组合（外层缩放 × 形变两轴
  均值），两侧必须同源同门控；形变层尺寸 / 密度由 `liquidGlassLayer` 记入
  `LiquidGlassState`，补偿按同一份 `liquidDeform` 复算（勿另写一份形变公式）。形变的位移
  不补偿：均匀平移下局部像素与屏幕像素仍 1:1；
- 弹层卡性能档固定 `HazePerformanceMode.Quality`（`PopupGlassCard` 的玻璃子层与磨砂子层）：
  Balanced 把输入采样降到约 0.79x，且宽模糊走「降采样副本」链（源缩小约 5 倍模糊再放大
  叠回），而形状跟卡补偿会逐帧改玻璃节点几何，采样相位每帧漂移，文字等高频背景在进出场
  与拖拽动画里会闪；Quality 为全分辨率输入 + 平台全分辨率模糊链。不要改回 Balanced（要
  降开销只能另找方案）；按钮 / 胶囊走 `glassSurface` 的 Balanced 不动（几何不逐帧重排）；
- `lightOrigin` 同时是**边光渐变轴的近端**与**光斑中心**：按住时那圈高光与光斑一起跟手，
  抬手按权重交叉淡回固定左上（不会跳轴，静止帧与既有观感逐像素一致）；`spotStrength`
  既是光斑强度也是这条「跟手权重」，所以「跟手」和「熄灭」是同一段进度；
- 指向权重还乘一个**离中心的连续斜坡**（`glassLightDirectedProximity`）：死区内为 0
  （袖珍圆钮点正中时边光留在左上），死区外 smoothstep 到 1。**不要改回硬阈值**——
  旧实现在死区边界直接换轴，按住划过中心会看到边光「啪」地翻方向；
- **按住期间不回弹**：指尖还在屏上时，形变一直跟手——内容列开始滚动、指尖滑出卡面
  和留白都不中断这一轮，只有真正抬起才走回弹（「手指还在就一直被扯着」）。禁止沿用
  「被滚动接管即冻结/收回」的旧口径：那一帧会读作「手指还在，卡自己弹回去了」。
  位移与放大仍由形变纯函数的 tanh 渐近曲线收住，扯再远也只渐近逼近当前软硬档的上限
  （标准 ≤ 20dp / ≤ 1.07，软端 ≤ 24dp / ≤ 1.09）；
- 位移分「跟随」与「残余」两截：**按下打断上一轮回弹**时，残余位移交给短弹簧收零，
  **禁止硬写 `Offset.Zero`**（那一帧卡片会跳回原点）；
- 按钮 / 胶囊是例外：它们没有可冻结的形变（只有整体放大），列表起手时把放大留在屏上
  会读作「按住了不动」，所以 `pressScale` 的 stolen 仍是立即收；指尖滑出边界（Cancel
  但未松手）则由 `holdOutsideBounds` 保持；
- 减少动态效果门控收在 `rememberLiquidGlassState`：`enabled` 之外还要与
  `rememberSystemAnimationsEnabled()` 取与——系统关动画后弹簧被压成瞬时，但位移幅度
  不会消失，读作一帧跳变；
- 按钮默认不做形变（`glassPressFeedback` 的 `liquidDeform` 默认 false：尺寸小、周围没有
  留白，位移会被容器裁或压到邻粒；见 PR checklist 的「防压邻」），边光与光斑照常跟手；
  已接入液态形变的胶囊（`ActionRow` / `BottomNavBar`）经 `liquidDeform = true` +
  `liquidGlassLayer` 同样走鼓起 / 拉伸 / 位移 / 回弹；
- **三态材质（`theme/LocalMaterialMode.kt`）**：`MaterialMode` 为 `Glass` / `Frosted` /
  `Plain`；组合根 `LocalMaterialMode` 默认 `Plain`（宿主偏好默认 `Frosted`），
  `currentMaterialMode()` 含 API 31+ 门控（低版本一律 `Plain`），`activeMaterialMode(state)`
  在无采样状态时回落 `Plain`。组件与宿主自定义表面按两条线判断：
  `有效材质 != Plain` 管材质底材、染色、内容色、投影档与采样源门控；`有效材质 == Glass`
  只决定材质底材是否走 Haze Glass（折射 / 玻璃光学 / 玻璃卡形状跟卡补偿）。形状不再按材质
  分叉：三材质共用同一个 kyant shapes 形状（`glassSurface` / `hazeGlassStyle` 单一
  `shape: Shape`，默认 `PillShape` 即 kyant `Capsule`）——Glass 的可见外轮廓只由原始 kyant
  形状 `createOutline` 裁切（`glassSurface` 的 Glass 分支 `.clip(shape)`、`PopupGlassCard`
  外壳 `graphicsLayer` clip）与沿 kyant 轮廓的自绘边光决定：`hazeGlassStyle` 固定
  `shaderSilhouette(false)`，关掉着色器按光学形状生成的轮廓 coverage 与 edgeSoftness 过渡
  （避免圆弧 SDF 在 kyant 连续曲率圆角内侧切出透明弧、把圆角读成圆弧）；`effect/HazeGlass.kt`
  的 `toHazeGlassOpticsShape` 映射成的 Haze `ContinuousCurvatureShape`（`style = Circular`，
  走轻量圆角着色器）只用于内部折射梯度 / 光学计算，不引入 Curvature 精确着色器的首帧开销
  （Haze 内置 specular / ambient / rim 关闭，边光沿原始 kyant 轮廓居中描边并裁到内侧），
  磨砂 / 普通直接用形状自己的 `createOutline`；
  旧 `ContinuousRoundedCornerShape` / `RoundedCornerShape` 仍兼容，其它 `Shape` 明确抛
  `IllegalArgumentException`（不静默回退到其它形状）。`Glass` 与 `Frosted` 都需要 Haze
  采样源，`Plain` 不挂。
- **`glassSurface` 三态**：单一 `shape: Shape = PillShape`（无 `fallbackShape` 双通道）——`Plain`
  用 `background(containerColor, shape)` 实心底；`Frosted`
  用 `clip(shape)` + `background(baseColor, shape)` + `hazeBlur(hazeFrostedStyle(HazeGlassBlurRadius, 解析后的 tint))`；
  `Glass` 走 Haze Glass 底材（`.clip(shape)` 精确轮廓 + `shape` 经 `toHazeGlassOpticsShape`
  映射为内部光学圆弧形状 + `shaderSilhouette(false)` 由外层 clip 裁形）。三态都画
  指尖光斑（`glassHighlights`，同一 `shape` 上）；**边光仅 Glass / Frosted 绘制，Plain 不画**。`PopupGlassCard`
  同样按有效材质选择玻璃 / 磨砂 / 白卡：玻璃必须同时有 `glassStyle`，磨砂用 `blurStyle`（默认
  `hazeFrostedCardStyle()`：`HazeGlassCardBlurRadius` + `glassTint`，保留与玻璃同口径的
  反向缩放与扩采、含液态形变两轴），普通不挂任何 Haze 节点；指尖光斑同样三材质共用（始终挂
  `HazeGlassOutline`），边光由 `edgeLightEnabled = material != Plain` 开关。`hazeGlassStyle`
  的 `cornerScale` 在 Style 求值块内逐帧读取并缩放 kyant 圆角参数（`RoundedRectangle` 缩放
  `cornerRadius`、`UnevenRoundedRectangle` 逐角缩放 `cornerRadii`、`Capsule` 半径由尺寸决定
  不缩放参数），再映射为内部光学圆弧形状 `ContinuousCurvatureShape(style = Circular)`。
- **边光仅玻璃 / 磨砂；按压放大、液态拖拽形变回弹三材质共用**：
  - 边光：`glassSurface` 的 `glassHighlights(edgeLightEnabled = …)`、`HazeGlassOutline`
    （`PopupGlassCard` 按有效材质传 `edgeLightEnabled`）、`glassTopEdgeLight`、
    `glassCardEdgeLight` 均只在 `Glass` / `Frosted` 绘制，Plain（含 API < 31）不画；关闭边光时
    `HazeGlassOutline` 仍保留指尖光斑；
  - 按压放大：`glassPressFeedback` 统一走 `pressScale`（Q弹放大 + `holdOutsideBounds` + 同一条
    探针驱动 `liquid`），不按材质门控、不再回退 `pressFeedback`；
  - 液态：`rememberLiquidGlassState` 不按材质传 `false`——只在组件不启用 / 退场 / 不交互时
    关闭（如 `PopupMenuPopup` 的 `motion.shown && expanded`、`WeekPickerCardShell` 的展开态），
    `PopupMenuCard` 的 `liquidOn` 只看 `liquid != null`；宿主采样门控只决定材质底材是否挂载，
    不得用来关闭这些效果；
- 两条渐近上限写在形变纯函数里、不靠调用点自觉：放大 ≤ `1.07`、位移 ≤ `20dp`（tanh
  渐近收住、不硬钳也不设拐点）；弹层卡的投影留白为左右上 64dp、下 96dp，超出会被宿主
  窗口切边；
- 光斑 / 边光指向的取色与半径常量属 `effect`（`HazeGlass.kt` 私有）：层序不允许
  `effect` 反向 import `motion`，所以这一族的视觉真值只能落在材质层。绘制几何
  （形状轮廓 + 两档描边路径）走 `drawWithCache` 缓存，只在尺寸变化时重建。
- **聚焦描边不吃玻璃边光**：输入框 / 搜索框聚焦时传
  `glassSurface(edgeLightAlpha = { 1f - 描边进度 })`（`() -> Float`，绘制期读取不触发重组）。
  边光画在 `drawContent()` **之后**（加色 `BlendMode.Plus`），会罩在调用点随后挂的 2dp
  聚焦描边上、把蓝色洗成玻璃描边；聚焦态一律呈现普通描边。已接 `SheetSearchField` /
  `WebAddressBar` / `AiChatInputBar`。聚焦描边本体统一走 `fieldStroke`（绘制期读进度画内描边，
  进度为 0 跳过），逐帧不再重建 `Modifier.border`。

### 1.11 按压拖动选中（`pressDragSelect`）

- 原语：`motion/PressDragSelect.kt` —— `rememberPressDragTargets()`（容器 + 目标的坐标与
  按压源登记表）+ `Modifier.pressDragSelect(targets, onSelect, enabled, canStart, targetEnabled)`
  挂在**容器**上。按下某目标后不松手、滑到另一目标，高亮（与普通按下同一套 `pressFeedback`）
  随指尖换行；在目标上松手即执行；滑出容器 / 目标间隙只清高亮，不执行。
- 目标侧接线：`pressFeedback(targets.sourceOf(key), shape)` 与 `clickable/selectable` **必须
  共用同一个源**，否则代发的 `Press` / `Cancel` 落不到它的按压反馈；坐标用
  `Modifier.onGloballyPositioned { targets.placeTarget(key, it) }`，**排在 `pressFeedback`
  之前**（取未缩放的那一档，划过时命中框不抖）。
- 接管规则：目标自己的 clickable 负责普通点按（本手势只观察），触点离开起始目标后才接管、
  在 **Initial pass** 消费 move（挡滚动与拉伸回弹），down / up 都不消费——一次点按绝不
  执行两次；`activated` 是粘性的（出去又滑回起点松手仍由本手势执行）。
- `canStart` 是滚动容器与跨目标跟踪的二选一开关：内容可滚（菜单列 / 矮屏周数网格）时返回
  false，拖动仍是滚动，接入前后行为一致。
- 已接：`PopupMenuContent`（行序号为 key）与周数选择弹窗 `WeekPickerCard`（周数为 key，
  `canStart = { !geometry.scrollable }`）。
- 「滑出后松手不收起」不需要本原语额外接线：弹层收起由窗口在 **按下** 时判定
  （`PopupLayout` 只看 ACTION_DOWN 越界与 ACTION_OUTSIDE）。

---

## 2. 已登记的例外

| 例外 | 位置 | 理由 |
|---|---|---|
| 预览里的裸色值 / 假数据 | `freshui/src/debug/**` | 不在守卫扫描面内，且不进 release AAR |
| `Color.darkened(factor)` 的 `factor` 语义 | `freshui/theme/ColorExt.kt` | 传的是「保留的亮度比例」（0.85f = 压暗 15%），不是压暗量；KDoc 已写明 |

---

## 3. 提交前自查（PR checklist）

```
[ ] 新增/修改的 public 参数：modifier 是否在第一个可选位置
[ ] 是否引入了业务值 remember / 数据模型 / @DrawableRes
[ ] 是否有 KDoc 说明契约（手势、焦点、键盘、动效、采样源）
[ ] 新组件是否在 FreshShowcase 里出现，深浅各一
[ ] 是否引入了 5 个共享文案键（应为 0）
[ ] 是否写了裸色值 / 裸 N.sp / tween(300)
[ ] 宿主用到的符号是否 public，库内辅助是否 internal
[ ] 是否 import 了 `com.fangyi.classpp.*` / `androidx.glance`（边界守卫会拦）
```

命令：

```bash
./gradlew :freshui:compileDebugKotlin      # 库 + src/debug 预览
./gradlew :freshui:testDebugUnitTest       # 颜色 / 字体 / 边界守卫
./gradlew :app:assembleDebug               # 宿主侧调用点

# 库内不得出现宿主包名与 Glance
rg -n "^import com\.fangyi\.classpp" freshui/src/main
rg -n "androidx\.glance" freshui/src/main
# 共享文案键（应为 0）
rg -n "R\.string\.(settings_cancel|settings_confirm|edit_confirm|edit_delete|sync_syncing)" freshui/src
```
