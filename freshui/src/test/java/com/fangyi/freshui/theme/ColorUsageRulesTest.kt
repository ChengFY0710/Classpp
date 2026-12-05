package com.fangyi.freshui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 颜色规范守卫：把《颜色使用规范》（docs/颜色使用规范.md）的静态检查固化为单元测试，
 * 随 `./gradlew :app:testDebugUnitTest` 执行。
 *
 * 扫描范围是**双根**：令牌在 `:freshui`（`freshui/src/main/java/.../ui/theme`），业务代码在
 * `:app`。规则只对「theme 目录之外」的代码生效，与模块归属无关。
 *
 * 规则：
 * 1. 业务代码（`ui/theme` 外，含库内 effect / motion / component）不得出现 `Color(0x…)` 裸色值；
 *    功能调色板与预览数据按白名单放行。
 * 2. 不得直接 import `ui/theme/Color.kt` 的顶层色值 val（`Error` / `Correct` / `Primary` 等），
 *    取色必须经 `MaterialTheme.colorScheme` / `MaterialTheme.freshColors`。
 * 3. `MaterialTheme.isDarkTheme` 只允许既定的深浅分档场景（课程调色板参数、按压反馈方向、
 *    标签文字压暗系数、台历视觉/remember key、滑杆标记透明度分档、磨砂卡与周数弹窗墨色分档），
 *    不得用于手动挑选不同色值。
 * 4. `colorScheme.onSurfaceVariant` 已归一到 `freshColors.secondaryText`，业务代码零使用。
 *
 * 新增颜色请先在 `ui/theme/Color.kt` 定义浅/深成对值并在 `Theme.kt` 装配；确需例外时，
 * 先更新规范文档与这里的白名单。
 */
class ColorUsageRulesTest {

    /**
     * 双根扫描：令牌住在 `:freshui`，业务代码在 `:app`。
     *
     * 包名已按实施指导 7.2 方案 B 拆开（库 `com.fangyi.freshui.*`、宿主 `com.fangyi.classpp.*`），
     * 但规则判定仍只靠「物理目录」——theme 目录在库侧，其余一律视为业务代码（无论哪个模块），
     * 库内 effect / motion / component 因此同样受管辖。
     */
    private val freshuiRoot = locateFreshuiRoot()
    private val appRoot = locateAppRoot()
    private val themeRoot = File(freshuiRoot, "com/fangyi/freshui/theme")
    private val allFiles = sourceRoots()
        .flatMap { root ->
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .sortedBy { it.path }
                .toList()
        }
    private val businessFiles = allFiles.filterNot { it.isUnder(themeRoot) }

    /** 调色板与组件私有色的文件级白名单（规范第 11 节 2–4 条） */
    private val rawColorFileWhitelist = setOf(
        "com/fangyi/classpp/ui/schedule/CourseCard.kt", // 课程 18 色浅/深双表
        "com/fangyi/classpp/ui/note/NewTodoSheet.kt", // 标签 8 色板（深浅同值系有意）
        "com/fangyi/freshui/component/FreshSlider.kt", // MarkerPassedColor 滑杆标记
        "com/fangyi/classpp/ui/components/SheetComponentsPreviews.kt", // 纯预览文件
    )

    /** 直连顶层色值的挂账白名单（规范第 12 节 3 条，待迁移到 colorScheme.error） */
    private val themeValImportWhitelist = setOf(
        "com/fangyi/classpp/ui/schedule/CourseGrid.kt",
        "com/fangyi/classpp/ui/schedule/ScheduleHeader.kt",
    )

    @Test
    fun sourceTreeIsDiscoverable() {
        assertTrue("未找到库源码，工作目录可能不对：${freshuiRoot.absolutePath}", allFiles.size > 100)
        assertTrue("未找到 Color.kt", File(themeRoot, "Color.kt").isFile)
        assertTrue("未找到 Theme.kt", File(themeRoot, "Theme.kt").isFile)
    }

    @Test
    fun businessCodeHasNoRawColorLiterals() {
        val rules = listOf(Rule("裸色值 Color(0x…)", Regex("""\bColor\(0x""")))
        val violations = businessFiles
            .filterNot { it.relativePath() in rawColorFileWhitelist }
            .flatMap { file -> file.violationsOutsidePreviews(rules) }
        assertTrue(
            "颜色规范守卫失败：业务代码不得写裸色值，请改用 colorScheme / freshColors / " +
                "CourseColor.barColor / NewTagColorPalette：\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun themeColorValsAreNotImportedDirectly() {
        // ui/theme/Color.kt 的顶层色值名单（Dark* 全族含在内）
        val themeVals =
            "Primary|OnPrimary|OnPrimaryGlass|PrimaryContainer|OnPrimaryContainer|InversePrimary|" +
                "Background|Surface|OnSurface|OnSurfaceVariant|SurfaceContainerHigh|Outline|" +
                "OnSurfaceCard|BottomSheetColor|Error|OnError|ErrorContainer|OnErrorContainer|" +
                "Scrim|Correct|SwitchDisabled|UrgentOrange|UrgentYellow|UrgentGreen|Dark\\w+"
        val rule = Rule(
            "直连主题顶层色值",
            Regex("""import\s+com\.fangyi\.freshui\.theme\.($themeVals)\b"""),
        )
        val violations = businessFiles
            .filterNot { it.relativePath() in themeValImportWhitelist }
            .flatMap { file -> file.violations(listOf(rule)) }
        assertTrue(
            "颜色规范守卫失败：请改用 MaterialTheme.colorScheme / MaterialTheme.freshColors：" +
                "\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun isDarkThemeUsageIsBounded() {
        val allowedPatterns = listOf(
            // 课程调色板参数：CourseColor.barColor(isDarkTheme)
            Rule("调色板参数", Regex("""\bbarColor\(""")),
            // 按压反馈明暗方向：PressShade.Brighten / PressShade.Darken
            Rule("按压反馈方向", Regex("""\bPressShade\.""")),
            // 标签文字压暗系数：TagTextDimFactor* / TaskTagTextDimFactor*
            Rule("压暗系数", Regex("""\w*DimFactor""")),
            // 滑杆默认值标记黑色透明度分档：MarkerAlphaLight / MarkerAlphaDark（规范 6.4 第 6 类）
            Rule("标记透明度分档", Regex("""\bMarkerAlpha(Light|Dark)\b""")),
            // 深浅分档标志的局部变量（台历视觉 / 标签色 remember key / 磨砂卡与周数弹窗墨色分档）
            Rule("局部变量", Regex("""\bval\s+(dark|darkTheme)\s*=""")),
        )
        val violations = businessFiles.flatMap { file ->
            file.readLines(Charsets.UTF_8).mapIndexedNotNull { index, line ->
                val trimmed = line.trim()
                if (!trimmed.contains("isDarkTheme")) return@mapIndexedNotNull null
                if (trimmed.startsWith("import ") || trimmed.startsWith("//") ||
                    trimmed.startsWith("/*") || trimmed.startsWith("*")
                ) {
                    return@mapIndexedNotNull null
                }
                val matched = allowedPatterns.firstOrNull { it.regex.containsMatchIn(line) }
                if (matched == null) {
                    "${file.relativePath()}:${index + 1}: isDarkTheme 越界使用 -> ${trimmed}"
                } else {
                    null
                }
            }
        }
        assertTrue(
            "颜色规范守卫失败：isDarkTheme 只允许规范 6.4 的既定场景（调色板参数 / 按压反馈方向 / " +
                "压暗系数 / 台历视觉与 remember key / 滑杆标记透明度分档 / 磨砂卡与周数弹窗墨色分档）：\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun onSurfaceVariantStaysRetired() {
        assertNoViolations(
            businessFiles,
            listOf(
                Rule(
                    "colorScheme.onSurfaceVariant",
                    Regex("""colorScheme\.onSurfaceVariant\b"""),
                ),
            ),
            "颜色规范守卫失败：onSurfaceVariant 已归一到 freshColors.secondaryText" +
                "（规范第 12 节 9 条），不要再新增使用：\n",
        )
    }

    private fun assertNoViolations(files: List<File>, rules: List<Rule>, message: String) {
        val violations = files.flatMap { file -> file.violations(rules) }
        assertTrue(message + violations.joinToString("\n"), violations.isEmpty())
    }

    /**
     * 逐行找 [rules] 违规，但跳过文件末尾的预览段。预览段从首个预览标记开始到文件末尾：
     * `@Preview` 注解、`val XxxPreview…` 预览常量（含 GroupCard `PreviewIconItems` 这类
     * 多行预览数据）或「// ---- 预览 ----」分节注释。预览专用的辅助 composable 可能不带
     * `@Preview`（如 `NoteCardShowcase`），故按文件布局放行，**预览段必须保持在文件末尾**。
     */
    private fun File.violationsOutsidePreviews(rules: List<Rule>): List<String> {
        val violations = mutableListOf<String>()
        var inPreviewRegion = false
        readLines(Charsets.UTF_8).forEachIndexed { index, line ->
            if (!inPreviewRegion && previewMarkerRegex.containsMatchIn(line)) {
                inPreviewRegion = true
                return@forEachIndexed
            }
            if (!inPreviewRegion) violations += violations(line, index, rules)
        }
        return violations
    }

    private val previewMarkerRegex = Regex(
        """@Preview\b|\bval\s+\w*Preview\w*\b|//\s*-+\s*预览\s*-+""",
    )

    private fun File.violations(line: String, index: Int, rules: List<Rule>): List<String> =
        rules.mapNotNull { rule ->
            if (rule.regex.containsMatchIn(line)) {
                "${relativePath()}:${index + 1}: ${rule.label} -> ${line.trim()}"
            } else {
                null
            }
        }

    private fun File.violations(rules: List<Rule>): List<String> =
        readLines(Charsets.UTF_8).flatMapIndexed { index, line -> violations(line, index, rules) }

    private fun File.relativePath(): String = relativeTo(owningRoot()).invariantSeparatorsPath

    /** 文件属于哪个模块根：白名单与违规行号都按「模块内相对路径」输出，两模块不冲突 */
    private fun File.owningRoot(): File =
        sourceRoots().firstOrNull { isUnder(it) }
            ?: error("${absolutePath} 不在任何已知源码根下：${sourceRoots().map { it.absolutePath }}")

    private fun File.isUnder(dir: File): Boolean {
        val path = canonicalPath
        val dirPath = dir.canonicalPath
        return path == dirPath || path.startsWith(dirPath + File.separator)
    }

    private fun sourceRoots(): List<File> = listOf(appRoot, freshuiRoot)

    /**
     * `:freshui` 源码根：从 `:app` 目录跑测试时是 `../freshui/src/main/java`，
     * 从 `:freshui` 目录跑时是 `src/main/java`（守卫后续迁库后仍可用）。
     */
    private fun locateFreshuiRoot(): File {
        val candidates = listOf("../freshui/src/main/java", "freshui/src/main/java", "src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/freshui/theme/Color.kt").isFile }
            ?: error("Cannot locate :freshui source root from ${File(".").absolutePath}")
    }

    /** `:app` 源码根：以 `MainActivity.kt` 为锚点，避免把库侧目录误认成 app。 */
    private fun locateAppRoot(): File {
        val candidates = listOf("src/main/java", "../app/src/main/java", "app/src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/classpp/MainActivity.kt").isFile }
            ?: error("Cannot locate :app source root from ${File(".").absolutePath}")
    }

    private data class Rule(val label: String, val regex: Regex)
}
