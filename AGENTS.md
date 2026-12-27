# 项目开发要求
在未特殊指明情况下，禁止任何模拟器/真机验证！

## 中文文案标点规范
- 界面中文文案禁止使用全角分号「；」：并列项用「、」，句间停顿用「，」。
- 界面中文文案禁止出现句号「。」（含多句文案的每个句尾）：需要断句时用「，」，或拆成多条文案。
- 例外：`SettingsCard` 纯描述卡（只有标题和描述、无控件与点击）下方的描述文字，可以使用
  「；」与「。」方便阅读。
- 适用范围：`strings.xml`、Kotlin / Compose 中用户可见的硬编码文案（按钮、提示、Toast、通知、
  小组件、描述等）、WebView / JS 桥接展示给用户的 Toast 与错误提示，以及会展示给用户的拼接文本
  （如多个上课地点）。不含代码注释、AI 提示词与工具描述、测试数据、应用内 Markdown 文档。
- 新增或修改文案后按上述规则自查。

## CardSection 间距规范
- 全项目禁止覆盖 `CardSection` 的默认间距：调用点一律不传 `spacing` / `titleSpacing`。
- 分组纵向节奏只由 `freshui/theme` 的 `CardSectionSpacing` / `CardSectionTitleSpacing` 统一决定
  （当前卡↔卡 10dp、标题↔首卡 8dp）；不得为实现局部视觉而在调用点覆盖。

## 浮层层级动效规范
- `FadeOverlayDialog`（整屏压暗的页内居中对话框）永不触发 `OverlaySheet` 缩小后退：
  调用点传 `OverlaySheet(covered = ...)` 时，一律不得把 `FadeOverlayDialog` 的可见态 /
  挂载态并入 `covered`。
- 层级由 `FadeOverlayDialog` 自带的整屏遮罩表达，浮层保持原位即可；再叠一层缩小后退
  是对同一动作的重复表达。
- `covered` 只用于「上层是浮层或底部弹卡」的叠层场景（另一个 `OverlaySheet`、
  `BottomSelectSheet` 及其上搭的 `BottomTextFieldCard` 输入卡），此时两层同帧同曲线反向播放。

## Haze 磨砂规范
- 材质三态由 `freshui/theme/LocalMaterialMode.kt` 下发：`Glass`（Haze Glass 材质底材：折射 /
  染色 / 玻璃光学）、`Frosted`（普通高斯模糊 + 同款染色）、`Plain`（无材质底材，库内浮层
  顶栏模糊与选择卡底面模糊也关闭）。组件与宿主自定义表面统一用 `effect/HazeGlass.kt` 的
  `activeMaterialMode(state)` 解析有效材质（无采样状态 / API<31 即 `Plain`）：`!= Plain` 管
  材质底材、染色、内容色、投影档与采样门控；`== Glass` 只决定材质底材是否走 Haze Glass
  （折射 / 玻璃光学 / 玻璃卡形状跟卡补偿）。形状三材质共用同一个 kyant shapes 形状
  （`glassSurface` / `hazeGlassStyle` 单一 `shape: Shape`，默认 `PillShape` 即 kyant `Capsule`）：
  Glass 的可见外轮廓只由原始 kyant 形状 `createOutline` 裁切（`glassSurface` 的 Glass 分支
  `.clip(shape)`、`PopupGlassCard` 外壳 `graphicsLayer` clip）与沿 kyant 轮廓的自绘边光决定：
  `hazeGlassStyle` 固定 `shaderSilhouette(false)`，关掉着色器按光学形状生成的轮廓 coverage 与
  edgeSoftness 过渡（否则圆弧 SDF 会在 kyant 连续曲率圆角内侧切出透明弧、把圆角读成圆弧）；
  `effect/HazeGlass.kt` 的 `toHazeGlassOpticsShape` 映射成的 `ContinuousCurvatureShape`
  （style 固定 `Circular`，走轻量圆角着色器）只用于内部折射梯度 / 光学计算，与
  AndroidLiquidGlass 同一分工（外轮廓精确裁切、内部光学保持圆弧近似，不引入 Curvature
  精确着色器的首帧开销；Haze 内置 specular / ambient / rim 关闭，Glass 与磨砂共用原始 kyant
  形状的同一套自绘边光，描边沿原轮廓居中绘制并裁到轮廓内侧）；磨砂 / 普通
  直接用形状自己的 `createOutline`；旧 `ContinuousRoundedCornerShape` / `RoundedCornerShape`
  仍兼容，其它 Shape 明确抛 `IllegalArgumentException`（不静默回退到其它形状）。
  禁止再拿 `hazeState != null` 当玻璃开关。
- 玻璃 / 磨砂都需要采样源，`Plain` 不挂；宿主采样源挂载与 `hazeState` 下发按有效材质门控，
  门控收在材质层。`Frosted` 复用玻璃的 `glassTint` / 模糊半径 / `onPrimaryGlass` / 投影档，
  样式经 `HazeBlurStyles.kt` 的 `hazeFrostedStyle` / `hazeFrostedCardStyle` 构造并 remember。
- 边光（面内边光 / 顶缘光束 `glassTopEdgeLight` / 选择卡四周边光 `glassCardEdgeLight`）仅
  `Glass` / `Frosted` 绘制，普通材质（含 API<31 的 Plain）不画：`glassSurface` 的
  `glassHighlights(edgeLightEnabled = …)`、`HazeGlassOutline(edgeLightEnabled = …)`、
  `glassTopEdgeLight` / `glassCardEdgeLight` 内部门控统一按有效材质关闭边光，但仍保留指尖光斑；
- 指尖光斑（`glassHighlights` 光斑）、Q 弹按压放大（`glassPressFeedback` 统一走 `pressScale`）
  与液态拖拽形变回弹（`rememberLiquidGlassState` / `liquidGlassLayer` / `liquidGlassGesture`）
  三材质共用，不按材质或 `hazeState` 门控（Plain 与 API<31 同样生效）；采样门控只决定材质
  底材是否挂载，不得用来关闭这些效果。
- 顶栏渐进模糊（设置页 / 待办 / 日程 / `OverlaySheet` 顶栏，课表页除外）默认不挂载：
  内容滚入顶栏下方才挂 `hazeBlur` 并随滚动进度渐显（`topBarBlurProgress` /
  `TopBarBlurFadeDistance`），静止在顶部不产生模糊开销；只画模糊、不叠任何实色或渐变遮罩，
  不受材质模式与开关门控。模糊绘制层统一向下多画 `TopBarBlurOverhang`（`topBarBlurOverhang`）
  但保持布局高度不变，不顶起、不影响内容内缩与手势区。
- 禁用 `HazeSourceSelection.All`。所有 `HazeInput.Sources` 一律使用 `HazeSourceSelection.Behind`
  （Haze 2 默认值）：只采样 z 序位于最近祖先 hazeSource 之后的源（无匹配祖先时回退为全部源），
  避免无视 z 序把前景 / 效果自身内容采进模糊。
- 采样输入统一通过 `freshui/effect/HazeBlurStyles.kt` 的 `hazeSources()` 构造，
  不要在调用点自行创建 `HazeInput.Sources`。
- 玻璃材质（Haze Glass）全 app 唯一入口 `freshui/effect/HazeGlass.kt`：观感只改
  `hazeGlassStyle` 与同文件的自绘边光（模糊 / 圆角 / 染纱在 Style，边光 / 描边在
  `drawGlassEdgeLight`——加色 `BlendMode.Plus` + 左上→右下定向渐变、光色随染色取色，
  Haze 固定白 rim 已关闭）；形状在 `hazeGlassStyle` 内逐帧按 `cornerScale` 缩放 kyant 圆角参数
  （`RoundedRectangle` 缩放 `cornerRadius`、`UnevenRoundedRectangle` 逐角缩放 `cornerRadii`、
  `Capsule` 半径由尺寸决定不缩放参数），再映射为内部光学的圆弧形状 `ContinuousCurvatureShape`
  （`style = Circular`，可见轮廓仍由原始 kyant 形状裁切）——缩放动画期间圆角始终等于
  `cornerRadius × cornerScale`，与 `PopupGlassCard` 的采样补偿同源；
  按钮与胶囊底材一律用 `glassSurface` + `glassPressFeedback`（同一交互源，液态状态共用），
  玻璃卡用 `HazeGlassSurface`。不得在调用点自行拼 `Modifier.hazeGlass`，也不得再引入
  第二套玻璃库（kyant backdrop 已于 2026-12-06 全量删除）。
- 浮层卡片顶边的「顶缘光束」也是这套边光的派生：唯一入口 `glassTopEdgeLight`
  （同文件，加色 + 玻璃染色向白混合 + 纵向连续软晕 1→28dp（离屏层内横向光束渐变 ×
  `DstIn` 纵向 alpha 蒙版逐像素衰减，无阶梯）+ 横向「中心亮 × 两端沿圆角隐没」，
  光铺满整条顶边并沿 36dp 圆角散尽），`OverlaySheet` 挂成卡片最后一张子层（顶栏顶段
  不透明，画在下面会被盖掉）。观感调 `SheetTopEdgeLight*` 常量，不得在调用点自绘第二份顶缘光。
- 底部选择卡的四周边光同样是这套边光的派生：唯一入口 `glassCardEdgeLight`
  （同文件，全周长定向渐变沿用左上 80% → 中段 10% → 右下 75%，保留 1dp 亮线；外侧柔光
  换成与顶缘光束同款 1→28dp 连续宽晕（按卡片轮廓距离场生成的加色宽晕位图），光色随
  卡面底色向白混合、强度与顶缘光束共用 `edgeLightHeadroomAlpha` 加色余量换算，仅玻璃 / 磨砂
  绘制（普通不画），`BottomSelectSheet` 挂成卡片最后一张子层（空内容、
  不参与命中测试）。不得在调用点自绘其它边光；边光参数门控收在 modifier 内。
- 玻璃 / 磨砂的采样源一律复用本页 / 本浮层已有的 HazeState（同一节点同时喂顶栏磨砂与材质，
  只录一次）；`activeMaterialMode` 的门控收在材质层，宿主只按当前材质决定是否挂源 / 下发
  `hazeState`（玻璃与磨砂都要，普通不要）。只录底色型页面（WebView）把底色画进 hazeSource
  内侧，见 `WebViewPageScaffold`。
- 玻璃**只能采样自己真正压着的那一层**：贴在不透明卡面上的玻璃（如 `BottomSelectSheet`
  顶栏的取消 / 确认胶囊）不得直接用宿主页面 / 浮层的 hazeState——卡面不透明，玻璃会变成
  穿过卡面照见底层内容的「透视窗」。做法是把卡面单独成层（底色 + 磨砂，`hazeSource` 排在
  底色与磨砂之前才录得到），胶囊采样卡面自己的 state。
- 弹层（PopupMenuPopup）退场保持活采样毛玻璃，调用点不得按退场把 hazeState 置 null；
  菜单项点击动作在点选帧直接执行。采样源重写安全由 Haze 断链采样（不可变快照）保证，
  不需要在调用点按重写窗口退让整条 Haze 链。

  ## git提交规则
  - 没有特殊指明，不准擅自提交。
  - 若指明提交但未指明提交的分支，默认提交至main分支。
  - 提交命名按“新增/优化/修复：XXXXX”格式命名，言简意赅。

  ## 圆角使用规范
  - 除6dp及以下圆角，其余一律使用shapes库的圆滑圆角。
  - 课表页课程卡片的圆角是用户可调项（0–16dp、默认 6dp），恒用 shapes 库圆滑圆角（含 ≤6dp 档），不得改回 RoundedCornerShape。

## 组件库 API 规范
- `:freshui` 对外暴露的组件 API（参数顺序、状态、图标、数据模型、字号、可见性、预览、命名、
  文案、动效十条）以 `docs/组件库API规范.md` 为准，新增或改 public API 前先读它的 PR checklist。
- 图标全仓唯一源 `FreshIcons`（`com.fangyi.freshui.icon`）：宿主与库都不得新增图标 drawable。
  新增图标 = 把矢量 XML 放进 `tools/icons/` + 重跑 `python tools/gen_fresh_icons.py` +
  同步 `FreshIconsTest` 数量断言。框架资源例外（通知小图标 / Glance / 自适应启动图标）除外。
- 组件预览集中在 `freshui/src/debug/java/com/fangyi/freshui/showcase/`（不进 release AAR）；
  业务卡片预览留在 `app/.../ui/components/SheetComponentsPreviews.kt`。
- 依赖方向恒为 `app → :freshui`：库内不得 import `com.fangyi.classpp.*` 或 `androidx.glance`，
  `theme` 不得引用 `effect` / `motion` / `component`，库不得持有 17 个跨层共享文案键。
  以上由 `freshui/src/test/.../FreshBoundaryTest.kt` 在 `:freshui:testDebugUnitTest` 中锁死。