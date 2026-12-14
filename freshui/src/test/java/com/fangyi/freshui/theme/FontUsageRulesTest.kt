package com.fangyi.freshui.theme

import com.fangyi.freshui.codeLinesOutsidePreviews
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 字体规范守卫：把《字体使用规范》的静态检查固化为单元测试，随
 * `./gradlew :freshui:testDebugUnitTest` 执行。
 *
 * 扫描范围是**双根**：令牌在 `:freshui`（`freshui/src/main/java/com/fangyi/freshui/theme`），
 * 业务代码在 `:app`。规则只对「theme 目录之外」的代码生效，与模块归属无关。
 * 与 `ColorUsageRulesTest` 同一口径：源码先经 [codeLinesOutsidePreviews] 剥离注释并跳过
 * 文件末尾的真实预览段（注释里的示例 `TextStyle(` / `14.sp` 不再误报）。
 *
 * 规则：
 * 1. 业务代码（`ui/theme` 外，含库内 effect / motion / component；Glance 文本样式等
 *    「令牌等价物」除外——见 [tokenEquivalentFileWhitelist]）不得出现
 *    数字 `.sp` 字面量、内联 `TextStyle(`、
 *    `lineHeight` / `letterSpacing` / `fontFamily` 赋值，也不得 import `sp`。
 * 2. 全项目不得使用 Compose `FontWeight.Bold`；Glance 的 `GlanceFontWeight.Bold` 不在
 *    该规则内（小组件字体走 `FontFamily` 系统字体族，当前统一 Medium，未使用 Bold）。
 *    `FontWeight.Black` 只允许出现在 `ui/theme`。
 * 3. `fontFeatureSettings` 只允许作为等宽数字 token 的实现出现在 `TextTokens.kt`。
 *
 * 新增文字请使用 [FreshTextTokens]、`MaterialTheme.freshTextStyles` 或
 * `MaterialTheme.typography`；确需例外时，先更新规范文档与这里白名单。
 */
class FontUsageRulesTest {

    /** 双根扫描：令牌在 `:freshui`，业务代码在 `:app`（判定只看目录，不看模块） */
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

    /**
     * 与 theme 同级的「令牌等价物」：桌面小组件（Glance）的文本样式。
     *
     * Glance 的 [androidx.glance.text.TextStyle] 与 Compose 的类型不通用（无 CompositionLocal、
     * 无 Typography），只能就地构造 fontSize / fontWeight / fontFamily，因此本文件天然带裸
     * `N.sp` 与 `fontFamily =` 赋值。它的性质与 `theme/Type.kt` 相同——是令牌到平台类型的
     * 最后一跳，不是业务侧写死字号，故与本规则同等放行。
     *
     * 该文件原在 `ui/theme/`（随 theme 目录自动豁免），Phase 0 破环时随 Glance 依赖一起
     * 迁到 `widget/`，此处登记以免误判。
     */
    private val tokenEquivalentFileWhitelist = setOf(
        "com/fangyi/classpp/widget/WidgetTheme.kt",
        // Markdown 行内代码/高亮的 span 圆角（4/3/1sp）：只服务 ExtendedSpans 的背景绘制、
        // 不进字号阶梯，也不作为 token 复用。它的依赖（mikepenz markdown）是纯业务向的，
        // 按实施指导 4.2 留在 app；Phase 4 起随 Markdown 渲染归入 ui/ai（不再是 theme 包）。
        "com/fangyi/classpp/ui/ai/ChatMarkdownSpans.kt",
    )

    private val businessFiles = allFiles
        .filterNot { it.isUnder(themeRoot) }
        .filterNot { it.relativePath() in tokenEquivalentFileWhitelist }

    @Test
    fun sourceTreeIsDiscoverable() {
        assertTrue("未找到库源码，工作目录可能不对：${freshuiRoot.absolutePath}", allFiles.size > 100)
        assertTrue("未找到 TextTokens.kt", File(themeRoot, "TextTokens.kt").isFile)
    }

    @Test
    fun businessCodeUsesTypographyTokensOnly() {
        val rules = listOf(
            Rule("数字 .sp 字面量", Regex("""\b\d+(?:\.\d+)?\.sp\b""")),
            Rule("内联 TextStyle", Regex("""\bTextStyle\s*\(""")),
            Rule("lineHeight 赋值", Regex("""\blineHeight\s*=""")),
            Rule("letterSpacing 赋值", Regex("""\bletterSpacing\s*=""")),
            Rule("fontFamily 赋值", Regex("""\bfontFamily\s*=""")),
            Rule("sp import", Regex("""import\s+androidx\.compose\.ui\.unit\.sp""")),
        )
        assertNoViolations(businessFiles, rules)
    }

    @Test
    fun boldWeightIsRetired() {
        assertNoViolations(
            allFiles,
            listOf(
                Rule(
                    "FontWeight.Bold（GlanceFontWeight.Bold 例外）",
                    Regex("""(?<!Glance)FontWeight\.Bold\b"""),
                ),
            ),
        )
    }

    @Test
    fun blackWeightStaysInTheme() {
        assertNoViolations(
            businessFiles,
            listOf(Rule("FontWeight.Black", Regex("""FontWeight\.Black\b"""))),
        )
    }

    @Test
    fun tabularNumbersAreTokenized() {
        val allowed = File(themeRoot, "TextTokens.kt").canonicalFile
        val violations = allFiles
            .filterNot { it.canonicalFile == allowed }
            .flatMap { it.violations(Regex("""fontFeatureSettings\s*="""), "fontFeatureSettings 赋值") }
        assertTrue(
            "fontFeatureSettings 只允许出现在 TextTokens.kt 的等宽数字 token 中：\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    private fun assertNoViolations(files: List<File>, rules: List<Rule>) {
        val violations = files.flatMap { file ->
            rules.flatMap { rule -> file.violations(rule.regex, rule.label) }
        }
        assertTrue(
            "字体规范守卫失败，请改用 FreshTextTokens / freshTextStyles：\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    private fun File.violations(regex: Regex, label: String): List<String> =
        codeLinesOutsidePreviews().mapNotNull { line ->
            if (regex.containsMatchIn(line.code)) {
                "${relativePath()}:${line.number}: $label -> ${line.raw.trim()}"
            } else {
                null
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

    private fun locateFreshuiRoot(): File {
        val candidates = listOf("../freshui/src/main/java", "freshui/src/main/java", "src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/freshui/theme/TextTokens.kt").isFile }
            ?: error("Cannot locate :freshui source root from ${File(".").absolutePath}")
    }

    private fun locateAppRoot(): File {
        val candidates = listOf("src/main/java", "../app/src/main/java", "app/src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/classpp/MainActivity.kt").isFile }
            ?: error("Cannot locate :app source root from ${File(".").absolutePath}")
    }

    private data class Rule(val label: String, val regex: Regex)
}
