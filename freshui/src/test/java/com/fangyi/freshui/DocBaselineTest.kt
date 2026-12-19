package com.fangyi.freshui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 文档基线守卫：`freshui/README.md`、`docs/组件库API规范.md`、颜色 / 间距规范与
 * `docs/AGENTS.md` 里的基线数字必须与当前源码实测一致，防止功能迭代后文档静默过期。
 * 任一计数变化时按失败信息同步对应文档即可（纯 JVM 扫描，不涉及设备验证）。
 */
class DocBaselineTest {

    private val freshuiDir: File = listOf(
        File("."),
        File(".."),
        File("freshui"),
        File("../freshui"),
    ).map { it.canonicalFile }.firstOrNull {
        File(it, "src/main/java/com/fangyi/freshui/theme/Color.kt").isFile
    } ?: error("Cannot locate :freshui module from ${File(".").absolutePath}")

    private val repoRoot: File = freshuiDir.parentFile ?: freshuiDir
    private val mainRoot = File(freshuiDir, "src/main/java/com/fangyi/freshui")
    private val testRoot = File(freshuiDir, "src/test/java")
    private val debugRoot = File(freshuiDir, "src/debug/java")

    private val componentFiles: List<File> = File(mainRoot, "component")
        .listFiles { f -> f.isFile && f.extension == "kt" }
        .orEmpty()
        .sortedBy { it.name }

    private val componentFilesCount: Int get() = componentFiles.size

    /** `component/` 下 public `@Composable` 声明数（与 ShowcaseCoverageTest 同一解析口径） */
    private val publicComposables: Int by lazy {
        componentFiles.sumOf { file ->
            val code = file.readText(Charsets.UTF_8).stripComments()
            ComposablePattern.findAll(code).count { match ->
                "@Composable" in match.groupValues[1] &&
                    !PrivateOrInternal.containsMatchIn(match.groupValues[1])
            }
        }
    }

    private val iconCount: Int by lazy {
        val source = File(mainRoot, "icon/FreshIcons.kt").readText(Charsets.UTF_8)
        IconPattern.findAll(source).count()
    }

    private val zhStringKeys: List<String>
    private val enStringKeys: List<String>

    init {
        fun keys(path: String): List<String> {
            val text = File(freshuiDir, path).readText(Charsets.UTF_8)
            return StringNamePattern.findAll(text).map { it.groupValues[1] }.toList()
        }
        zhStringKeys = keys("src/main/res/values/strings.xml")
        enStringKeys = keys("src/main/res/values-en/strings.xml")
    }

    private val testClassCount: Int by lazy {
        testRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .count { file ->
                val code = file.readText(Charsets.UTF_8).stripComments()
                TestAnnotationPattern.containsMatchIn(code)
            }
    }

    private val testCount: Int by lazy {
        testRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { file ->
                val code = file.readText(Charsets.UTF_8).stripComments()
                TestAnnotationPattern.findAll(code).count()
            }
    }

    private val previewCount: Int by lazy {
        debugRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sumOf { file ->
                val code = file.readText(Charsets.UTF_8).stripComments()
                PreviewPattern.findAll(code).count()
            }
    }

    private val previewGroupCount: Int by lazy {
        val showcase = File(debugRoot, "com/fangyi/freshui/showcase/FreshShowcase.kt")
            .readText(Charsets.UTF_8)
        PreviewNamePattern.findAll(showcase)
            .map { it.groupValues[1].substringBefore(" · ") }
            .toSet()
            .size
    }

    private val galleryFileCount: Int by lazy {
        val showcaseDir = File(debugRoot, "com/fangyi/freshui/showcase")
        showcaseDir.listFiles { f ->
            f.isFile && f.extension == "kt" &&
                f.name != "FreshShowcase.kt" && f.name != "ShowcaseScaffold.kt"
        }.orEmpty().size
    }

    private val colorValCount: Int by lazy {
        File(mainRoot, "theme/Color.kt").readText(Charsets.UTF_8).stripComments()
            .lines().count { TopLevelValPattern.containsMatchIn(it) }
    }

    private val freshColorsTokenCount: Int by lazy {
        val code = File(mainRoot, "theme/Theme.kt").readText(Charsets.UTF_8).stripComments()
        val body = FreshColorsBodyPattern.find(code)?.groupValues?.get(1)
            ?: error("未找到 FreshColors 数据类定义")
        FreshColorsFieldPattern.findAll(body).count()
    }

    private val spacingTokenCount: Int by lazy {
        File(mainRoot, "theme/Spacing.kt").readText(Charsets.UTF_8).stripComments()
            .lines().count { TopLevelValPattern.containsMatchIn(it) }
    }

    @Test
    fun freshuiReadmeBaselineMatchesSource() {
        assertDocContains(
            File(freshuiDir, "README.md"),
            "$componentFilesCount 个源文件、$publicComposables 个 public `@Composable` 声明",
            "$iconCount 个图标",
            "${zhStringKeys.size} 组中英文文案",
            "$testClassCount 个测试类 / $testCount 个 `@Test`",
            "$componentFilesCount 个通用组件源文件",
            "${zhStringKeys.size} 键中英一一对应",
            "$galleryFileCount 个 Gallery",
            "$previewGroupCount 组 × 深浅 = $previewCount 个 @Preview",
            "$testClassCount 个测试类：守卫",
            "库自有文案 ${zhStringKeys.size} 键",
            "测试侧共 $testClassCount 个类 / $testCount 个 `@Test`",
        )
    }

    @Test
    fun apiSpecAndStringResourcesStayCurrent() {
        assertEquals("中文 / 英文文案键数不一致", zhStringKeys.size, enStringKeys.size)
        assertEquals("中英文文案键顺序 / 集合不一致", zhStringKeys, enStringKeys)
        assertDocContains(
            File(repoRoot, "docs/组件库API规范.md"),
            "当前 ${zhStringKeys.size} 键",
            "$previewCount 个 `@Preview`",
        )
        assertDocContains(
            File(freshuiDir, "src/main/res/values/strings.xml"),
            "中英各 ${zhStringKeys.size} 键",
        )
    }

    @Test
    fun themeSpacingAndAgentsNumbersMatchSource() {
        assertDocContains(
            File(repoRoot, "docs/颜色使用规范.md"),
            "$colorValCount 个顶层 val",
            "FreshColors`（$freshColorsTokenCount token）",
            "`glassTint`",
            "`glassSpecular`",
            "`glassAmbient`",
        )
        assertDocContains(
            File(repoRoot, "docs/间距使用规范.md"),
            "$spacingTokenCount 个全局 token",
            "Spacing.kt` 全部 $spacingTokenCount 个",
            "`CardShadowPadding`",
            "`CardShadowBottomPadding`",
        )
        // AGENTS.md 现行放在仓库根（历史位置 docs/AGENTS.md）：两处任取其一
        val agentsDoc = File(repoRoot, "AGENTS.md").takeIf { it.isFile }
            ?: File(repoRoot, "docs/AGENTS.md")
        assertDocContains(
            agentsDoc,
            "标题↔首卡 8dp",
        )
    }

    private fun assertDocContains(file: File, vararg snippets: String) {
        assertTrue("文档不存在：${file.absolutePath}", file.isFile)
        val text = file.readText(Charsets.UTF_8)
        val missing = snippets.filterNot { text.contains(it) }
        assertTrue(
            "${file.name} 的基线数字 / 文案与源码实测不一致，请同步：\n" +
                missing.joinToString("\n") { "  - 缺少：$it" },
            missing.isEmpty(),
        )
    }

    private companion object {
        /** 顶层 val 声明（允许 public / internal 可见性前缀；类属性有缩进不匹配） */
        val TopLevelValPattern = Regex("""^(?:public\s+|internal\s+)?val\s+""")
        val ComposablePattern = Regex(
            """((?:(?:@\w+(?:\([^)]*\))?|public|internal|private|inline|suspend|operator)\s+)*)""" +
                """fun\s+(?:<[^>]*>\s*)?((?:[\w.<>?, ]+\.)?[A-Za-z_]\w*)\s*\(""",
        )
        val PrivateOrInternal = Regex("""\b(internal|private)\b""")
        val IconPattern = Regex("""val (\w+): ImageVector by lazy""")
        val StringNamePattern = Regex("<string\\s+name=\"([^\"]+)\"")
        val TestAnnotationPattern = Regex("""(?m)^\s*@Test\b""")
        val PreviewPattern = Regex("""@Preview\b""")
        val PreviewNamePattern = Regex("@Preview\\(name = \"([^\"]+)\"")
        val FreshColorsBodyPattern = Regex("""data class FreshColors\((.*?)\n\)""", RegexOption.DOT_MATCHES_ALL)
        val FreshColorsFieldPattern = Regex("""\bval\s+\w+\s*:""")
    }
}
