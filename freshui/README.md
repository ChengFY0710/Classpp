# FreshUI 组件库

> **模块**：`:freshui`（目录 `freshui/`，namespace `com.fangyi.freshui`，Android Library）
> **消费方**：`:app` 是唯一业务宿主；`:consumer-check` 是公开 API 的传递性编译探针
> **展示画廊**：子模块 `:freshui:web`（目录 `web/`，Compose Multiplatform / Wasm，独立构建、不进 Android AAR），见 [web/README.md](web/README.md)
> **基线**：2026-12-26 —— `component/` 下 55 个源文件、54 个 public `@Composable` 声明（含 `Modifier` 扩展）、114 个图标、46 组中英文文案、34 个测试类 / 243 个 `@Test`（数字由 `DocBaselineTest` 对源码实测校验）
> **规范**：[组件库 API 规范](../docs/组件库API规范.md)是公开 API 的唯一约束；颜色 / 字体 / 间距分别见 [颜色使用规范](../docs/颜色使用规范.md)、[字体使用规范](../docs/字体使用规范.md)、[间距使用规范](../docs/间距使用规范.md)

---

## 1. 定位与边界

FreshUI 把 Classpp 的**设计系统 + 通用交互组件**收在一个独立 Gradle 模块里，让 `:app` 只写业务。模块内是 100% Kotlin + Jetpack Compose，`minSdk = 24`，`compileSdk = 37`（AGP 9 DSL）。

| 库负责 | 库不负责 |
|---|---|
| 主题槽位与 token（颜色、字号、间距、形状、动效） | 业务数据模型（`Todo` / `CourseEntry` / `RepeatRule`） |
| 通用卡、行、表单、滚轮、浮层、弹卡、菜单 | 业务卡片（`DayTaskCard` / `DateSelectionCard` / `DayTimeline` 等，留在 `:app/ui/components/`） |
| 行为型 `Modifier` 扩展与通用手势 / 键盘处理 | 宿主状态（如「今天」时钟）、持久化、网络、学校适配 |
| 图标集 `FreshIcons`（全仓唯一图标源） | Glance 小组件、通知 / 启动器等框架资源 |

**依赖方向恒为 `app → :freshui`**，库内不得 import `com.fangyi.classpp.*` 或 `androidx.glance`，`theme` 不得反向依赖 `effect` / `motion` / `component`。层序为：

```
theme  ←  effect  ←  motion  ←  component  ←  :app
```

以上边界由静态守卫测试在 `:freshui:testDebugUnitTest` 中锁死。依赖声明中 Compose / Material 3 / Haze / Kyant 等出现在公开签名里的第三方类型走 `api`，实现体内部依赖（Coil、activity-compose、preview tooling）走 `implementation`，宿主无需重复声明。

---

## 2. 目录地图

```
freshui/
├── build.gradle.kts                         # 模块构建与 api / implementation 依赖
├── src/main/java/com/fangyi/freshui/
│   ├── theme/                               # 设计 token 与主题装配
│   │   ├── Theme.kt                         # FreshTheme / freshColors / freshTextStyles / isDarkTheme
│   │   ├── Color.kt, ColorExt.kt            # 深浅色值与 HSL 派生扩展
│   │   ├── ThemeAccent.kt, AccentSpec.kt    # 9 档主题色 / 预设与自定义主题色解析
│   │   ├── AccentDerivation.kt, ThemeMode.kt # HSL 派生规则 / 外观模式与偏好持久化
│   │   ├── TextTokens.kt, Type.kt, Fonts.kt # 语义化文字 token 与字体家族
│   │   ├── Spacing.kt, Shape.kt             # 间距与连续曲率形状
│   │   ├── LocalMaterialMode.kt             # 玻璃 / 磨砂 / 普通三态材质与门控
│   │   ├── Indication.kt                    # 全局涟漪退场（NoOpIndication）
│   │   └── StableWindowInsets.kt            # 稳定系统栏让位
│   ├── effect/                              # Haze 2 磨砂 / 玻璃材质（HazeGlass）与共享采样接线
│   ├── motion/                              # Motion token + 按压 / 转场 / 弹层 / 视差等原语
│   ├── icon/FreshIcons.kt                   # 114 个 ImageVector，由生成脚本产出
│   └── component/                           # 55 个通用组件源文件（见第 4 节）
├── src/main/res/values{,-en}/strings.xml    # 库自有文案，46 键中英一一对应
├── src/debug/java/com/fangyi/freshui/showcase/
│   └── FreshShowcase.kt + 5 个 Gallery + ShowcaseScaffold # 6 组 × 深浅 = 12 个 @Preview，不进 release AAR
├── src/test/java/com/fangyi/freshui/        # 34 个测试类：守卫 + 组件 / 动效行为单测
└── web/                                     # :freshui:web 子模块：FreshUI 展示画廊网页（Kotlin/Wasm，见 web/README.md）
```

---

## 3. 快速接入

宿主声明依赖（`:app/build.gradle.kts`）：

```kotlin
dependencies {
    implementation(project(":freshui"))
}
```

入口主题是 `FreshTheme`。业务宿主通常在它之上再包一层自己的入口（如 `AppTheme` 注入「今天」状态）：

```kotlin
FreshTheme(
    darkTheme = darkTheme,      // 设置页手动覆盖后的最终值，不是系统值
    // 预设：AccentSpec.Preset(ThemeAccent.Blue) —— 另有 HyperOs / XmuBlue / Teal /
    // Green / Purple / Orange / Pink / SduRed；自定义：AccentSpec.Custom(seed)，全派生
    accent = DefaultAccentSpec,
) {
    // 业务页面
}
```

组件只消费 token，不自带业务配色和字号：

```kotlin
Text(
    text = "分组标题",
    style = FreshTextTokens.sectionTitle,
    color = MaterialTheme.freshColors.secondaryText,
)
Icon(
    imageVector = FreshIcons.Add,
    contentDescription = null,
    tint = MaterialTheme.colorScheme.primary,
)
CardSection(title = "分组标题") {
    // 卡片内容
}
```

基础控件（`FreshSwitch` / `FreshSlider` / 滚轮等）已收为库内组件，宿主经 `SettingsCard` 等上层组件消费。

AGP 9 的 `R` 不跨模块传递：库文案在 `com.fangyi.freshui.R`，app 侧看不到；凡跨层共用的按钮文案一律由调用方传参（见第 8 节）。

---

## 4. 组件清单

按用途分组列出主要 public 入口，参数和契约以各文件 KDoc 为准。

| 分组 | 主要 API |
|---|---|
| 基础控件 | `SelectionGrid`、`ColorSwatchCard`、`TimeProperty`、`EmptyState`(+`EmptyStateActionButton`)、`LoadingOverlay` / `LoadingCard`、`SheetPillButton` / `DialogPillButton` |
| 表单与行卡 | `SheetTextField` / `SheetTextFieldGroup`、`SheetTextArea`、`PinnedSheetSearchField`、`WebAddressBar`、`SettingsCard`(+`SettingsCardwithIcon` / `SettingsInfoHeaderCard` / `SettingsRowText`)、`SelectCard`、`RowChoiceCard`、`TagChoosingCard`、`GroupCard`、`ChecklistCard` |
| 浮层与弹卡 | `OverlaySheet`（拖拽关闭 / 半屏 / 钉底槽 / lazy 内容）、`BottomSelectSheet` 及 `BottomSelectCard` / `BottomNumberSelectCard` / `BottomTimeSelectCard` / `BottomDateSelectCard` / `BottomColorSelectCard` / `BottomTextFieldCard`、`FadeOverlayDialog`、`ConfirmDialogCard`、`PopupMenuCard` / `PopupMenuPopup` |
| 容器与展示 | `CardSection` / `CardSectionTitle`、`SheetCard`、`SheetInfoCard` / `SheetInfoBanner` / `SheetInfoPillRow`、`TitleInfoCard`、`NoteCard`、`NoteCardSectionHeader`、`ActionRowCard`、`ActionRow`(+`ActionRowItem`)、`AiChatInputBar`、`BottomNavBar`(+`NavTabItem`) |
| 行为型扩展 | `Modifier.menuOutsideTapDismiss`、`BackHandlerHidesKeyboard`、`groupInAlphabetOrder`、`rememberImeVisible` |

组件统一遵循 API 十条：**`modifier` 是第一个可选参数、状态由宿主持有、不收 `@DrawableRes`、不收业务模型、字号走 token、public 带 KDoc、有预览、命名 `Fresh` 前缀只留给门面与图标集、共用文案参数化、动效走 motion token**。例外的登记见 [组件库 API 规范 §2](../docs/组件库API规范.md)。

需要注意的契约示例：

- `OverlaySheet` / `BottomSelectSheet` 的 `onDismiss` 只是「请求关闭」：宿主清掉 `visible`，组件播完退场才回调 `onDismissed`，此后才移出组合；
- `GroupCard.onMove` 要求调用方**同步**重排 `items`，否则落位后会弹回旧顺序；
- 公开面收口：`FreshSwitch` / `FreshSlider`、`NumberWheel` / `HorizontalNumberWheel`、`SheetSearchField`、`PopupMenuContent`、`NoteCardSwipeLayer` 等只服务库内的组件为 `internal`，宿主消费其上层的 `SettingsCard` / `Bottom*SelectCard` / `PinnedSheetSearchField` / `NoteCard` 等；库已启用 `explicitApiWarning()`，新增 public 声明需显式写可见性与返回类型。

---

## 5. 主题系统

| 入口 | 说明 |
|---|---|
| `MaterialTheme.colorScheme` | 显式装配的 M3 槽位（primary / background / surface / outline / error / scrim 等）；未用槽位保留 M3 基线，启用前必须先装配 |
| `MaterialTheme.freshColors` | 自定义调色板：`secondaryText`、`onSurfaceCard`、`negative`、`switchDisabled`、`hazeTint`、`bottomSheetColor`、紧急 / 存储 / AI 光场专用色等 |
| `MaterialTheme.freshTextStyles` | 角色化文字样式（由 `FreshTextTokens` + 主题派生） |
| `MaterialTheme.isDarkTheme` / `accentSpec` | 当前主题模式与主题色（预设/自定义），色彩缓存的失效依据 |
| `buildFreshColorScheme` / `buildFreshColors` | 组合外取同一套色（如 Glance 小组件 `WidgetTheme`），不允许另抄色值 |

`FreshTheme` 还在根部统一关闭 M3 涟漪（按压反馈交给 `motion`）、提供稳定系统栏 inset。取色顺序必须是 `colorScheme` 槽位 → `freshColors` → 已登记的功能调色板；业务代码禁止裸色值、禁止直连 `theme/Color.kt` 顶层常量、禁止用 `isDarkTheme` 自己挑色（白名单例外已登记在规范里）。

字号常规档 `11 / 12 / 14 / 16 / 20 / 23sp`，展示数字 `32 / 52 / 64sp`，特殊展示档 `17 / 24 / 40sp`；字重只用 Normal / Medium / SemiBold（`Bold` 禁用，衬线台历数字用 `Black`），会变化的数字走带 `tabularNumbers()` 的 token。间距、形状、玻璃与文字的完整口径见上述三份规范文档和 `docs/AGENTS.md`。

---

## 6. 图标

`FreshIcons`（`com.fangyi.freshui.icon`）是全仓**唯一图标源**：112 个 `ImageVector` 常量，`by lazy` 摊薄首帧开销；填充色只是占位黑，实际配色一律由 `Icon(tint =)` 决定。

- 新增图标：把矢量 XML 放进 `tools/icons/`，重跑 `python tools/gen_fresh_icons.py`，同步 `FreshIconsTest` 的数量断言；不要手改生成文件里的 pathData；
- 库和 app 都不再持有图标 drawable，库内零 `R.drawable` / `painterResource` / `@DrawableRes` 由 `FreshBoundaryTest` 锁死；
- 例外：通知小图标、Glance `ic_calendar_regular`、自适应启动图标属框架 API 要求资源 id，留在 app；位图 Logo / 背景图不是图标。

---

## 7. 动效与视觉特效

`motion/Motion.kt` 是时长 / 曲线 / 弹簧的唯一定义点：`FastMillis`、`SheetEnterMillis`、`PopupExitMillis`、`Overlay` 等；调用点不写 `tween(300)`，新参数先登记成 token。其上有 `pressFeedback` / `pressScale` / `glassPressFeedback`、`OverlaySheet` 转场、`CrossPage`、`ExpandCollapse`、`PopupMotion`、`Overscroll`、`TiltParallax` 等原语。

`effect/` 收拢 Haze 2 的共享接线：

- `hazeSources(state)` 固定 `HazeSourceSelection.Behind`，**禁用 `All`**；
- `hazeTopBarStyle`（以及库内 `hazeCardStyle`）构造可复用 `HazeBlurStyle`——2.1 按 identity 比较，必须 `remember`，动态值以 `State` 传入；
- 顶栏渐进模糊默认不挂：内容滚入顶栏下方才渐显，进度用 `topBarBlurProgress`（渐显距离 `TopBarBlurFadeDistance`）算、`opacity` 传入 `hazeTopBarStyle`，进度 0 时不挂 `hazeBlur`（课表页顶栏按自己的日期带进度）；
- 菜单弹层退场保持活采样，调用方不要按退场把采样源置 null。

---

## 8. 文案与本地化

库自有文案 46 键，位于 `values/strings.xml` 与 `values-en/strings.xml`，中英一一对应，随 AAR 发布。跨层共用的 `settings_cancel` / `settings_confirm` / `edit_confirm` / `edit_delete` / `sync_syncing` 等键**不得出现在库内**：确认 / 取消 / 删除文案全部作为必填参数传入。界面中文文案遵守 `docs/AGENTS.md` 的标点规范（禁用全角分号与句号，纯描述卡例外）。

---

## 9. 预览与验证

`src/debug/.../showcase/` 是视觉回归基线：`FreshShowcase` 提供基础控件、表单、浮层、弹卡与菜单、卡片、液态玻璃六组预览，每组深浅各一（12 个 `@Preview`）。预览不进 release AAR；`ShowcaseCoverageTest` 保证每个 public `@Composable` 都在预览中出现（行为型 API 有白名单），并反查预览里的库 import 没有野指针。

测试侧共 34 个类 / 243 个 `@Test`，其中 6 类守卫覆盖 token 使用、边界与文档基线：

| 守卫 | 约束 |
|---|---|
| `ColorUsageRulesTest` | 裸色值、直连 `Color.kt`（动态解析顶层 val 名单）、`isDarkTheme` 手动挑色 |
| `FontUsageRulesTest` | 裸 `N.sp`、内联 `TextStyle`、废弃字号 |
| `FreshBoundaryTest` | 库不依赖 app / Glance、层序方向、库内零 drawable、17 个共享文案键 |
| `FreshIconsTest` | 114 个图标成员与 JVM 全量 pathData 解析 |
| `ShowcaseCoverageTest` | public 组件预览覆盖与反向 import 校验 |
| `DocBaselineTest` | 文档基线数字与源码实测同步（组件 / 图标 / 文案键 / 预览 / 测试 / token 数） |

提交前跑：

```bash
./gradlew :freshui:compileDebugKotlin      # 库 + src/debug 预览
./gradlew :freshui:testDebugUnitTest       # 守卫 + 行为单测
./gradlew :consumer-check:compileDebugKotlin  # 公开 API 的第三方类型传递性探针
./gradlew :app:assembleDebug               # 宿主调用点
```

---

## 10. 新增 / 修改组件

1. 先读 [组件库 API 规范](../docs/组件库API规范.md) 的十条规则与 PR checklist，确认参数顺序、无状态、图标、数据模型、字号、可见性、文案、动效；
2. 新颜色 / 字号 / 间距 / 动效参数先加 token 与规范，再改组件实现；图标走 `FreshIcons` 生成链路；
3. public API 写清契约 KDoc（手势、焦点、键盘、动效、采样源），只供库内使用的辅助保持 `internal`；
4. 在 `src/debug/.../showcase/` 补预览，深浅各一，并跑 `ShowcaseCoverageTest`；
5. 有纯逻辑（排序、IME 位移、菜单定位、动效曲线）的补 JVM 单测，不用模拟器 / 真机验证。

---

## 相关文档

- [组件库 API 规范](../docs/组件库API规范.md)
- [颜色使用规范](../docs/颜色使用规范.md) · [字体使用规范](../docs/字体使用规范.md) · [间距使用规范](../docs/间距使用规范.md)
- [项目开发要求（AGENTS.md）](../docs/AGENTS.md) · [技术栈](../docs/技术栈.md)
