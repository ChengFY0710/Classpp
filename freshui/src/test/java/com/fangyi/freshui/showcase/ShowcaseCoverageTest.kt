package com.fangyi.freshui.showcase

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 预览覆盖守卫：把 `docs/组件库API规范.md` §1.7「每个 public 组件至少在一页中出现一次」
 * 固化为 JVM 静态检查，随 `./gradlew :freshui:testDebugUnitTest` 执行。
 *
 * 两条方向：
 * 1. 正向（[everyPublicComponentAppearsInShowcase]）：`component` 目录下每个 public 顶层
 *    `@Composable` 都要在 `src/debug` 的代码里出现。注释先剥掉再判定——KDoc 里提一句
 *    不算陈列；行为型 API 与锚点 Popup 进白名单，每条写明理由（与 §1.7 的登记一致）；
 * 2. 反向（[showcaseReferencesOnlyExistingSymbols]）：`src/debug` 对 `com.fangyi.freshui.*`
 *    的 import 必须能在 `src/main` 找到同名声明，防止改名后预览变野指针。
 *
 * 扫描面只含 `component/`——`motion` / `effect` 是动效与效果原语，视觉由组件陈列代表，
 * 不参与「一组件一预览」的门槛。本守卫与 [com.fangyi.freshui.FreshBoundaryTest] 同属
 * JVM 静态检查：不编译预览、不碰设备。
 */
class ShowcaseCoverageTest {

    private val mainRoot = locateMainRoot()
    private val debugRoot = File(mainRoot.parentFile!!.parentFile!!, "debug/java")

    private val componentDir = File(mainRoot, "com/fangyi/freshui/component")

    /**
     * 白名单：无视觉产出的行为型 API，以及静态预览渲染不了的锚点 Popup。
     * 键是源码里声明的全名（带 receiver），值与 `docs/组件库API规范.md` §1.7 的登记一一对应。
     */
    private val whitelist = mapOf(
        "BackHandlerHidesKeyboard" to "只注册返回键拦截，无视觉",
        "Modifier.clearFocusOnTap" to "点击清焦 modifier，无视觉（indication = null）",
        "Modifier.imeFieldTracking" to "键盘让位回报 modifier，无视觉",
        "rememberTailReservePx" to "键盘尾量计算，无视觉",
        "rememberImeVisible" to "IME 可见态读取，无视觉",
        "Modifier.menuOutsideTapDismiss" to "菜单外点收起 modifier，无视觉",
        "Modifier.menuScrollDismiss" to "菜单滚动收起 modifier，无视觉",
        "rememberPopupActionGate" to "弹层重写闸 remember，无视觉",
        "PopupMenuPopup" to "锚点 Popup 窗口，静态预览不渲染，视觉由 PopupMenuContent 代表",
    )

    @Test
    fun sourceTreeIsDiscoverable() {
        assertTrue("未找到组件目录：${componentDir.absolutePath}", componentDir.isDirectory)
        val debugFiles = debugFiles()
        assertTrue("未找到预览源码目录：${debugRoot.absolutePath}", debugFiles.isNotEmpty())
        assertTrue(
            "扫描到的 public @Composable 过少（${publicComposables.size}），组件目录或解析规则可能失效",
            publicComposables.size >= 50,
        )
    }

    @Test
    fun everyPublicComponentAppearsInShowcase() {
        val debugText = debugFiles().joinToString("\n") { stripComments(it.readText(Charsets.UTF_8)) }
        val missing = publicComposables
            .filterNot { it.name in whitelist }
            .filterNot { namePattern(it.simpleName).containsMatchIn(debugText) }
            .map { it.location }
        assertTrue(
            "预览覆盖守卫失败：以下 public 组件没有出现在 src/debug 的预览代码里。" +
                "请把它加进对应的 Gallery（行为型 API 才允许进白名单，见 docs/组件库API规范.md §1.7）：\n" +
                missing.joinToString("\n"),
            missing.isEmpty(),
        )
    }

    @Test
    fun whitelistEntriesStayValid() {
        val declared = publicComposables.map { it.name }.toSet()
        val stale = whitelist.keys - declared
        assertTrue(
            "预览覆盖守卫失败：白名单里的符号在 component/ 下已不存在（改名或删除后要同步清理）：\n" +
                stale.joinToString("\n"),
            stale.isEmpty(),
        )
    }

    @Test
    fun showcaseReferencesOnlyExistingSymbols() {
        val declared = declaredNamesInMain()
        val generated = setOf("R", "BuildConfig")
        val unresolved = debugFiles().flatMap { file ->
            val text = stripComments(file.readText(Charsets.UTF_8))
            importPattern.findAll(text).mapNotNull { match ->
                val path = match.groupValues[1]
                if (path.endsWith(".*")) return@mapNotNull null
                val symbol = path.substringAfterLast('.')
                if (symbol in generated || symbol in declared) return@mapNotNull null
                "${file.relativeTo(debugRoot).invariantSeparatorsPath}: $symbol（import $path）"
            }.toList()
        }
        assertTrue(
            "预览覆盖守卫失败：src/debug 引用了 src/main 里不存在的符号（改名后的野指针）：\n" +
                unresolved.joinToString("\n"),
            unresolved.isEmpty(),
        )
    }

    // ---- 源码扫描 ----

    private data class ComposableDecl(val file: String, val line: Int, val name: String) {
        val simpleName: String get() = name.substringAfterLast('.')
        val location: String get() = "$file:$line: $name"
    }

    private val publicComposables: List<ComposableDecl> by lazy {
        componentDir.listFiles { f -> f.isFile && f.extension == "kt" }
            .orEmpty()
            .sortedBy { it.name }
            .flatMap { file ->
                val text = stripComments(file.readText(Charsets.UTF_8))
                publicComposablePattern.findAll(text).mapNotNull { match ->
                    val prefix = match.groupValues[1]
                    if ("@Composable" !in prefix) return@mapNotNull null
                    if (privateOrInternalPattern.containsMatchIn(prefix)) return@mapNotNull null
                    ComposableDecl(file.name, lineOf(text, match.range.first), match.groupValues[2])
                }
            }
            .toList()
    }

    /** `src/main` 全部文件的顶层声明名，供反向检查比对 */
    private fun declaredNamesInMain(): Set<String> {
        val names = mutableSetOf<String>()
        mainRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = stripComments(file.readText(Charsets.UTF_8))
                funPattern.findAll(text).forEach { names += it.groupValues[1] }
                propertyPattern.findAll(text).forEach { names += it.groupValues[1] }
                typePattern.findAll(text).forEach { names += it.groupValues[1] }
            }
        return names
    }

    private fun debugFiles(): List<File> = debugRoot.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .sortedBy { it.path }
        .toList()

    private fun namePattern(simpleName: String): Regex =
        Regex("""\b${Regex.escape(simpleName)}\b""")

    private fun lineOf(text: String, index: Int): Int =
        text.take(index).count { it == '\n' } + 1

    /**
     * 去掉行注释与块注释，字符串 / 字符字面量原样保留。
     * 块注释里的换行按原数量补回，保证违规行号可点开。
     */
    private fun stripComments(source: String): String {
        val out = StringBuilder(source.length)
        var i = 0
        while (i < source.length) {
            val c = source[i]
            val next = source.getOrNull(i + 1)
            when {
                c == '/' && next == '/' -> {
                    while (i < source.length && source[i] != '\n') i++
                }
                c == '/' && next == '*' -> {
                    i += 2
                    while (i < source.length && !(source[i] == '*' && source.getOrNull(i + 1) == '/')) {
                        if (source[i] == '\n') out.append('\n')
                        i++
                    }
                    if (i < source.length) i += 2
                }
                source.startsWith("\"\"\"", i) -> {
                    val end = source.indexOf("\"\"\"", i + 3)
                        .let { if (it < 0) source.length else it + 3 }
                    out.append(source, i, end)
                    i = end
                }
                c == '"' || c == '\'' -> {
                    out.append(c)
                    i++
                    while (i < source.length) {
                        val ch = source[i]
                        out.append(ch)
                        i++
                        if (ch == '\\' && i < source.length) {
                            out.append(source[i])
                            i++
                        } else if (ch == c) {
                            break
                        }
                    }
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }

    /**
     * `:freshui` 源码根：从 `:freshui` 目录跑测试时是 `src/main/java`，
     * 从仓库根跑时是 `freshui/src/main/java`。以组件目录为锚点，避免误认成 `:app` 的同名目录。
     */
    private fun locateMainRoot(): File {
        val candidates = listOf("src/main/java", "freshui/src/main/java", "../freshui/src/main/java")
        return candidates.map(::File)
            .firstOrNull { File(it, "com/fangyi/freshui/component/SheetCard.kt").isFile }
            ?: error("Cannot locate :freshui source root from ${File(".").absolutePath}")
    }

    private companion object {
        /** 注解 / 修饰符前缀（分组 1）+ `fun` 全名（分组 2，含 receiver） */
        val publicComposablePattern = Regex(
            """((?:(?:@\w+(?:\([^)]*\))?|public|internal|private|inline|suspend|operator)\s+)*)""" +
                """fun\s+(?:<[^>]*>\s*)?((?:[\w.<>?, ]+\.)?[A-Za-z_]\w*)\s*\(""",
        )

        val privateOrInternalPattern = Regex("""\b(internal|private)\b""")

        val funPattern = Regex(
            """\bfun\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?([A-Za-z_]\w*)\s*\(""",
        )
        val propertyPattern = Regex(
            """\b(?:val|var)\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?([A-Za-z_]\w*)\b""",
        )
        val typePattern = Regex("""\b(?:class|interface|object|typealias)\s+([A-Za-z_]\w*)""")

        val importPattern = Regex("""(?m)^\s*import\s+(com\.fangyi\.freshui\.[\w.]+)""")
    }
}
