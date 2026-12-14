package com.fangyi.freshui

import java.io.File

/** 源码扫描用的一行（行号 1 起）：[raw] 是原文，[code] 是剥离注释后的参与匹配文本 */
internal data class CodeLine(val number: Int, val raw: String, val code: String)

/**
 * 守卫测试共用的 Kotlin 注释剥离器：去掉行注释与块注释，字符串 / 字符字面量原样保留
 * （字符串里的 `//` 与块注释起始符不会被误当注释而截断该行）；块注释内的换行按原数量补回，
 * 保证行号与原文一一对应。
 */
internal fun String.stripComments(): String {
    val out = StringBuilder(length)
    var i = 0
    while (i < length) {
        val c = this[i]
        val next = getOrNull(i + 1)
        when {
            c == '/' && next == '/' -> {
                while (i < length && this[i] != '\n') i++
            }
            c == '/' && next == '*' -> {
                i += 2
                while (i < length && !(this[i] == '*' && getOrNull(i + 1) == '/')) {
                    if (this[i] == '\n') out.append('\n')
                    i++
                }
                if (i < length) i += 2
            }
            startsWith("\"\"\"", i) -> {
                val end = indexOf("\"\"\"", i + 3)
                    .let { if (it < 0) length else it + 3 }
                out.append(this, i, end)
                i = end
            }
            c == '"' || c == '\'' -> {
                out.append(c)
                i++
                while (i < length) {
                    val ch = this[i]
                    out.append(ch)
                    i++
                    if (ch == '\\' && i < length) {
                        out.append(this[i])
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

/** 文件末尾预览段的分节注释标记：`// ---------- 预览 ----------` */
private val PreviewDividerRegex = Regex("^\\s*//\\s*-+\\s*预览\\s*-+\\s*$")

/** 真正的 `@Preview` 注解行（KDoc 里的提及在注释剥离后已不存在） */
private val PreviewAnnotationRegex = Regex("^\\s*@Preview(?:\\s*\\(|\\s*$)")

private fun previewRegionStart(rawLines: List<String>, strippedLines: List<String>): Int? =
    rawLines.indices.firstOrNull { i ->
        PreviewDividerRegex.matches(rawLines[i]) ||
            PreviewAnnotationRegex.containsMatchIn(strippedLines.getOrElse(i) { "" })
    }

/**
 * 返回文件里参与守卫规则匹配的代码行（保留原行号）：
 * - 注释先经 [stripComments] 剥离，规则只匹配 [CodeLine.code]；
 * - 文件末尾的预览段整段跳过。预览段只认两种真正的标记：`// ---- 预览 ----` 分节注释
 *   与代码里的 `@Preview` 注解行。KDoc 里的 `@Preview` 提及随注释剥离消失；普通变量名
 *   （如 `imagePreviewScroll`）也不再被误判成预览标记而把文件剩余正式代码整段放过。
 */
internal fun File.codeLinesOutsidePreviews(): List<CodeLine> =
    readText(Charsets.UTF_8).codeLinesOutsidePreviews()

internal fun String.codeLinesOutsidePreviews(): List<CodeLine> {
    val rawLines = lines()
    val strippedLines = stripComments().lines()
    val end = previewRegionStart(rawLines, strippedLines) ?: rawLines.size
    return (0 until minOf(end, rawLines.size)).map { i ->
        CodeLine(
            number = i + 1,
            raw = rawLines[i],
            code = strippedLines.getOrElse(i) { "" },
        )
    }
}
