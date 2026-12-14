package com.fangyi.freshui.theme

import com.fangyi.freshui.codeLinesOutsidePreviews
import com.fangyi.freshui.stripComments
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 颜色规范守卫：把《颜色使用规范》（docs/颜色使用规范.md）的静态检查固化为单元测试，
 * 随 `./gradlew :freshui:testDebugUnitTest` 执行。
 *
 * 扫描范围是**双根**：令牌在 `:freshui`（`freshui/src/main/java/com/fangyi/freshui/theme`），
 * 业务代码在 `:app`。规则只对「theme 目录之外」的代码生效，与模块归属无关。
 *
 * 源码匹配统一经 [codeLinesOutsidePreviews]：先剥离注释（字符串里的 `//` 等不误伤），
 * 再跳过文件末尾的真实预览段（`// ---- 预览 ----` 分节注释或 `@Preview` 注解起）。
 * 不再用 `val XxxPreview` 之类的变量名启发式——它曾把 `imagePreviewScroll` 当成预览
 * 标记，令 AiChatInputBar 后半段正式代码整段逃过检查。
 *
 * 规则：
 * 1. 业务代码（`theme` 外，含库内 effect / motion / component）不得出现 `Color(0x…)` 裸色值；
 *    功能调色板与预览数据按白名单放行。
 * 2. 不得直接 import `theme/Color.kt` 的顶层色值 val（`Primary` / `Error` / `Correct` 等，
 *    名单从 Color.kt 动态解析）：Color.kt 顶层 val 已全部收为 `internal`，跨模块由编译器
 *    兜底；库内取色同样必须经 `MaterialTheme.colorScheme` / `MaterialTheme.freshColors`。
 * 3. `MaterialTheme.isDarkTheme` 只允许既定的深浅分档场景（课程调色板参数、按压反馈方向、
 *    标签文字压暗系数、台历视觉/remember key、滑杆标记透明度分档、磨砂卡与周数弹窗墨色分档），
 *    不得用于手动挑选不同色值。
 * 4. `colorScheme.onSurfaceVariant` 已归一到 `freshColors.secondaryText`，业务代码零使用。
 *
 * 新增颜色请先在 `freshui/theme/Color.kt` 定义浅/深成对值并在 `Theme.kt` 装配；确需例外时，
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

    /**
     * `Color.kt` 顶层色值名单：从源码动态解析全部顶层 `val`（类属性有缩进，不匹配；
     * 已含 `internal` 可见性前缀），新增常量自动纳入守卫，不再维护手写名单。
     */
    private val themeColorVals: List<String> by lazy {
        File(themeRoot, "Color.kt")
            .readText(Charsets.UTF_8)
            .stripComments()
            .lines()
            .mapNotNull { TopLevelValRegex.find(it)?.groupValues?.get(1) }
    }

    @Test
    fun sourceTreeIsDiscoverable() {
        assertTrue("未找到库源码，工作目录可能不对：${freshuiRoot.absolutePath}", allFiles.size > 100)
        assertTrue("未找到 Color.kt", File(themeRoot, "Color.kt").isFile)
        assertTrue("未找到 Theme.kt", File(themeRoot, "Theme.kt").isFile)
        assertTrue(
            "未从 Color.kt 动态解析出顶层色值（解析规则可能失效）：$themeColorVals",
            themeColorVals.containsAll(
                listOf("Error", "Correct", "PrimaryContainerSolid", "GlassTint"),
            ),
        )
    }

    @Test
    fun businessCodeHasNoRawColorLiterals() {
        val rules = listOf(Rule("裸色值 Color(0x…)", Regex("""\bColor\(0x""")))
        val violations = businessFiles
            .filterNot { it.relativePath() in rawColorFileWhitelist }
            .flatMap { file -> file.violations(rules) }
        assertTrue(
            "颜色规范守卫失败：业务代码不得写裸色值，请改用 colorScheme / freshColors / " +
                "CourseColor.barColor / NewTagColorPalette：\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun themeColorValsAreNotImportedDirectly() {
        val themeVals = themeColorVals.joinToString("|")
        val rule = Rule(
            "直连主题顶层色值",
            Regex("""import\s+com\.fangyi\.freshui\.theme\.($themeVals)\b"""),
        )
        val violations = businessFiles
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
            // 深浅分档标志的局部变量：只认 `val dark = MaterialTheme.isDarkTheme` 整句赋值，
            // 防止 `val dark = if (isDarkTheme) A else B` 借白名单绕过
            Rule("局部变量", Regex("""\bval\s+(dark|darkTheme)\s*=\s*MaterialTheme\.isDarkTheme\b""")),
        )
        val violations = businessFiles.flatMap { file ->
            file.codeLinesOutsidePreviews().mapNotNull { line ->
                val trimmed = line.code.trim()
                if (!trimmed.contains("isDarkTheme")) return@mapNotNull null
                if (trimmed.startsWith("import ")) return@mapNotNull null
                val matched = allowedPatterns.firstOrNull { it.regex.containsMatchIn(line.code) }
                if (matched == null) {
                    "${file.relativePath()}:${line.number}: isDarkTheme 越界使用 -> ${line.raw.trim()}"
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

    private fun File.violations(rules: List<Rule>): List<String> =
        codeLinesOutsidePreviews().flatMap { line ->
            rules.mapNotNull { rule ->
                if (rule.regex.containsMatchIn(line.code)) {
                    "${relativePath()}:${line.number}: ${rule.label} -> ${line.raw.trim()}"
                } else {
                    null
                }
            }
        }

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

    private companion object {
        /** Color.kt 顶层 val 声明（只匹配行首无缩进的声明，类属性有缩进不计） */
        val TopLevelValRegex = Regex("""^(?:public\s+|internal\s+)?val\s+([A-Za-z_]\w*)\b""")
    }
}
