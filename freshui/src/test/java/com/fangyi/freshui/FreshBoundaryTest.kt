package com.fangyi.freshui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 边界守卫：把实施指导 §2.3 的「库内六条不变量」固化为单元测试，随
 * `./gradlew :freshui:testDebugUnitTest` 执行。
 *
 * 与两个令牌守卫的分工：`ColorUsageRulesTest` / `FontUsageRulesTest` 管「怎么写」（令牌），
 * 本守卫管「能不能引用」（方向）。合起来正好覆盖六条不变量：
 *
 * | 不变量 | 守卫 |
 * |---|---|
 * | 1 不引用 app 侧符号（`data` / `schools` / `widget` / `ui.*`） | [libraryNeverImportsHostPackages] |
 * | 2 不 import `androidx.glance` | [libraryNeverImportsHostPackages] |
 * | 3 不接收数据模型（模型都定义在宿主侧） | 同 1；跨模块要用只能 import，被 1 拦下 |
 * | 4 不出现 17 个共享文案键 | [sharedStringsStayInHost] |
 * | 5 不写裸色值 / 裸字号 | `ColorUsageRulesTest` / `FontUsageRulesTest` |
 * | 6 `theme` 不依赖 `effect` / `motion` / `component` | [themeNeverDependsOnUpperLayers] |
 * | 7 不引用 drawable 资源（图标一律走 `FreshIcons`） | [libraryUsesNoDrawableResources] |
 *
 * 另加一条模块级检查 [moduleDeclaresNoHostDependency]：源码里偷偷 import 会被上表拦住，
 * 但 `implementation(project(":app"))` 这种构建脚本级的反向依赖只能在这里防。
 *
 * 包名已按实施指导 7.2 方案 B 拆开（库 `com.fangyi.freshui.*`、宿主 `com.fangyi.classpp.*`），
 * 所以「库不依赖 app」退化成一次前缀匹配——这是方案 B 的直接收益，不需要再逐条枚举
 * `data` / `schools` / `widget` / `ui.schedule` 等 8 个包名。
 */
class FreshBoundaryTest {

    private val libRoot = locateLibRoot()
    private val themeDir = File(libRoot, "com/fangyi/freshui/theme")

    private val libFiles = libRoot.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .sortedBy { it.path }
        .toList()

    /** 宿主包前缀：库内出现即反向依赖 */
    private val hostPackagePrefix = "com.fangyi.classpp"

    /**
     * 17 个跨层共享文案键（实施指导 §1.4）。库内一律参数化，不得持有。
     *
     * 前 5 个是 §8.3 点名必须参数化的键；其余 12 个随 C 档业务组件留在 app，登记在这里
     * 是为了防止将来又把业务文案搬回库里（`date_card_*` / `urgency_*` 这类语义只属于业务）。
     */
    private val sharedStringKeys = listOf(
        "settings_cancel", "settings_confirm", "edit_confirm", "edit_delete", "sync_syncing",
        "date_card_label", "date_card_repeat", "date_card_today", "date_card_tomorrow",
        "repeat_unit_day", "sync_connected_label", "todo_time_all_day",
        "urgency_critical", "urgency_high", "urgency_low", "urgency_medium", "urgency_none",
    )

    @Test
    fun sourceTreeIsDiscoverable() {
        assertTrue(
            "未找到库源码，工作目录可能不对：${libRoot.absolutePath}（${libFiles.size} 个 .kt）",
            libFiles.size >= 60,
        )
        assertTrue("未找到 theme 目录", themeDir.isDirectory)
        assertTrue("未找到 Color.kt", File(themeDir, "Color.kt").isFile)
        assertTrue("未找到 TextTokens.kt", File(themeDir, "TextTokens.kt").isFile)
    }

    @Test
    fun libraryNeverImportsHostPackages() {
        val importViolations = importLines(libFiles)
            .filter { it.text.contains(hostPackagePrefix) || it.text.contains("androidx.glance") }
            .map { it.toString() }
        // 全限定名 / 非 import 引用同样拦截（注释先剥离，KDoc 提及不计）
        val inlineViolations = libFiles.flatMap { file ->
            file.readText(Charsets.UTF_8).stripComments().lines().mapIndexedNotNull { index, line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("import ")) return@mapIndexedNotNull null
                if (!trimmed.contains(hostPackagePrefix) && !trimmed.contains("androidx.glance")) {
                    return@mapIndexedNotNull null
                }
                "${file.relativePath()}:${index + 1}: $trimmed"
            }
        }
        val violations = importViolations + inlineViolations
        assertTrue(
            "边界守卫失败：`:freshui` 不得引用宿主（$hostPackagePrefix.*）或 Glance。" +
                "依赖方向恒为 app → 库；要用宿主能力，改成参数（文案 / 回调 / slot）由调用方传入：\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun themeNeverDependsOnUpperLayers() {
        val upperLayers = listOf("effect", "motion", "component")
        val themeFiles = themeDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()
        val violations = importLines(themeFiles)
            .filter { line ->
                upperLayers.any { line.text.startsWith("import com.fangyi.freshui.$it") }
            }
            .map { it.toString() }
        assertTrue(
            "边界守卫失败：层序是 theme ← effect ← motion ← component ← app，" +
                "theme 只能向下被依赖，不能引用上层。需要动效/组件级能力时，说明它其实属于 theme：" +
                "\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun sharedStringsStayInHost() {
        // Kotlin 侧：R.string.<key> 的引用（注释先剥离，KDoc 提及不计）
        val keyPattern = Regex("""R\.string\.(${sharedStringKeys.joinToString("|")})\b""")
        val ktViolations = libFiles.flatMap { file ->
            file.readText(Charsets.UTF_8).stripComments().lines().mapIndexedNotNull { index, line ->
                val match = keyPattern.find(line) ?: return@mapIndexedNotNull null
                "${file.relativePath()}:${index + 1}: R.string.${match.groupValues[1]} -> ${line.trim()}"
            }
        }
        // 资源侧：连键名都不许出现（防止「引用改成同名资源」绕过上面的检查）
        val namePattern = Regex("""name="(${sharedStringKeys.joinToString("|")})"""")
        val resViolations = locateResDirs().flatMap { dir ->
            dir.walkTopDown()
                .filter { it.isFile && it.extension == "xml" }
                .sortedBy { it.path }
                .flatMap { file ->
                    file.readLines(Charsets.UTF_8).mapIndexedNotNull { index, line ->
                        val match = namePattern.find(line) ?: return@mapIndexedNotNull null
                        "${file.relativePath()}:${index + 1}: 资源键 ${match.groupValues[1]}"
                    }
                }
                .toList()
        }
        assertTrue(
            "边界守卫失败：17 个共享文案键必须由宿主以参数传入，库内不得持有" +
                "（改法见 docs/组件库API规范.md 第 9 条）：\n" +
                (ktViolations + resViolations).joinToString("\n"),
            ktViolations.isEmpty() && resViolations.isEmpty(),
        )
    }

    @Test
    fun moduleDeclaresNoHostDependency() {
        val buildFile = locateLibBuildFile()
        val text = buildFile.readText()
        assertFalse(
            "边界守卫失败：`:freshui` 不得依赖 `:app`（那会形成模块级循环）：${buildFile.path}",
            Regex("""project\(":app[:"]""").containsMatchIn(text),
        )
        assertFalse(
            "边界守卫失败：`:freshui` 不得引入 Glance（小组件是宿主能力）：${buildFile.path}",
            Regex("""\bglance\b""").containsMatchIn(text),
        )
    }

    /**
     * 图标守卫：库内图标一律走 [com.fangyi.freshui.icon.FreshIcons]（ImageVector），
     * 公开参数不得再收 `@DrawableRes`，实现不得再碰 `painterResource` / `R.drawable`
     * （文案资源 R.string 等不受此限）。注释先剥离，KDoc 里的历史提及不计。
     */
    @Test
    fun libraryUsesNoDrawableResources() {
        val banned = listOf(
            "@DrawableRes",
            "painterResource",
            "vectorResource",
            """R\.drawable\.""",
            """R\.mipmap\.""",
        ).map(::Regex)
        val violations = libFiles.flatMap { file ->
            file.readText(Charsets.UTF_8).stripComments().lines()
                .mapIndexedNotNull { index, line ->
                    banned.firstOrNull { it.containsMatchIn(line) }
                        ?.let { "${file.relativePath()}:${index + 1}: ${line.trim()}" }
                }
        }
        assertTrue(
            "图标守卫失败：库内不得引用 drawable 资源，图标请用 FreshIcons（ImageVector）" +
                "（文案资源不受此限）：\n" + violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    /**
     * 命名守卫：实现代码零外部出处痕迹。玻璃面液态拖拽的动效骨架参考过外部工程，出处只
     * 留在文档里（`docs` 与 `.mimocode` 的计划 / 排查记录）；源码里的符号名、KDoc 与注释
     * 一律只描述行为——顺手抄来的名字会让后来者误以为本项目依赖那个库。
     *
     * 扫描面是库与宿主的 `src/main`：文档与测试（含本方法自带的正则）不算违规。
     * `HyperOS` / `MIUI` 这类平台名不在扫描面内，那些是设备事实，不是参考来源。
     */
    @Test
    fun implementationCarriesNoExternalAttribution() {
        val banned = Regex(
            "(?i)nexio|haooz|softglass|glassdrag|computedragtransform|" +
                "interactivehighlight|inspectdraggestures",
        )
        val hostRoot = locateHostRoot()
        val hostFiles = hostRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()
        val violations = (libFiles + hostFiles).flatMap { file ->
            file.readLines(Charsets.UTF_8).mapIndexedNotNull { index, line ->
                val match = banned.find(line) ?: return@mapIndexedNotNull null
                "${file.relativeToHostOrLib(hostRoot)}:${index + 1}: ${match.value} -> ${line.trim()}"
            }
        }
        assertTrue(
            "命名守卫失败：源码里出现外部工程的名称 / 符号名，出处只允许留在文档里。" +
                "改注释与符号名（不是参数值，数值来自行为标定）：\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    /** 报错路径优先按宿主根相对、否则按库根相对 */
    private fun File.relativeToHostOrLib(hostRoot: File): String {
        val root = listOf(hostRoot, libRoot).firstOrNull { isUnder(it) }
            ?: return invariantSeparatorsPath
        return relativeTo(root).invariantSeparatorsPath
    }

    /** 宿主源码根（`app/src/main/java`），与库根同一套「模块目录 / 仓库根」双候选 */
    private fun locateHostRoot(): File {
        val candidates = listOf(
            "app/src/main/java",
            "../app/src/main/java",
            "../../app/src/main/java",
        )
        return candidates.map(::File)
            .firstOrNull { File(it, hostPackagePrefix.replace('.', '/')).isDirectory }
            ?: error("Cannot locate :app source root from ${File(".").absolutePath}")
    }

    /** 逐行取出 `import` 语句——只认真正的 import，KDoc 里的包名提及不计（DoD G4 的口径） */
    private fun importLines(files: List<File>): List<SourceLine> = files.flatMap { file ->
        val path = file.relativePath()
        file.readText(Charsets.UTF_8).stripComments().lines().mapIndexedNotNull { index, line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("import ")) SourceLine(path, index + 1, trimmed) else null
        }
    }

    /** 文件属于哪个根：库源码按库根、库资源按资源根，报错时路径可直接点开 */
    private fun File.relativePath(): String {
        val root = (listOf(libRoot) + locateResDirs()).firstOrNull { isUnder(it) }
            ?: error("$absolutePath 不在库源码或资源根下")
        return relativeTo(root).invariantSeparatorsPath
    }

    private fun File.isUnder(dir: File): Boolean {
        val path = canonicalPath
        val dirPath = dir.canonicalPath
        return path == dirPath || path.startsWith(dirPath + File.separator)
    }

    /**
     * `:freshui` 源码根：从 `:freshui` 目录跑测试时是 `src/main/java`，
     * 从仓库根跑时是 `freshui/src/main/java`。以 `Color.kt` 为锚点，避免误认成 `:app` 的同名目录。
     */
    private fun locateLibRoot(): File {
        val candidates = listOf("src/main/java", "freshui/src/main/java", "../freshui/src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/freshui/theme/Color.kt").isFile }
            ?: error("Cannot locate :freshui source root from ${File(".").absolutePath}")
    }

    /** 库资源根（`src/main/res`），与源码根同级 */
    private fun locateResDirs(): List<File> {
        val mainDir = libRoot.parentFile ?: error("源码根没有父目录：${libRoot.absolutePath}")
        return listOf(File(mainDir, "res"))
            .filter { it.isDirectory }
            .ifEmpty { error("Cannot locate :freshui res dir from ${libRoot.absolutePath}") }
    }

    /** 库构建脚本：按 `namespace` 锚定，防止把仓库根的 `build.gradle.kts` 误当成库的 */
    private fun locateLibBuildFile(): File {
        val candidates = listOf(
            File("build.gradle.kts"),
            File("freshui/build.gradle.kts"),
            File("../freshui/build.gradle.kts"),
        )
        return candidates.firstOrNull {
            it.isFile && it.readText().contains("""namespace = "com.fangyi.freshui"""")
        } ?: error("Cannot locate :freshui build script from ${File(".").absolutePath}")
    }

    private data class SourceLine(val path: String, val number: Int, val text: String) {
        override fun toString(): String = "$path:$number: $text"
    }
}
