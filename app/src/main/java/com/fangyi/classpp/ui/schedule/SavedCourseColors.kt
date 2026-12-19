package com.fangyi.classpp.ui.schedule

import android.content.Context

/** 用户命名的自定义课程色；[argb] 即种子色（无符号 32 位 0xAARRGGBB，恒不透明） */
data class SavedCourseColor(
    val name: String,
    val argb: Long,
)

/**
 * 已保存自定义课程色的持久化：SharedPreferences 单键存行表，每行「名称 + ARGB」。
 *
 * 与主题色已保存色（SavedAccentColorsPreferences）同构：名称由单行输入弹卡产生、
 * 不含换行；编码时防御性收掉行内分隔符，解码跳过损坏行，无法识别的记录整体回退空表——
 * 版本回退或外部损坏不崩溃。
 */
object SavedCourseColorsPreferences {
    private const val FILE_NAME = "saved_course_colors"
    private const val KEY_COLORS = "colors"

    fun load(context: Context): List<SavedCourseColor> =
        decodeSavedCourseColors(
            context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
                .getString(KEY_COLORS, null),
        )

    fun add(context: Context, color: SavedCourseColor) {
        save(context, load(context) + color)
    }

    fun save(context: Context, colors: List<SavedCourseColor>) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COLORS, encodeSavedCourseColors(colors))
            .apply()
    }
}

private const val ENTRY_SEPARATOR = '\n'
private const val FIELD_SEPARATOR = '\u001F'

/** 行表编码：`名称 + FIELD_SEPARATOR + ARGB 十六进制`，行间换行；名称内的分隔符收成空格 */
internal fun encodeSavedCourseColors(colors: List<SavedCourseColor>): String =
    colors.joinToString(ENTRY_SEPARATOR.toString()) { color ->
        val name = color.name
            .replace(ENTRY_SEPARATOR, ' ')
            .replace(FIELD_SEPARATOR, ' ')
        val argb = (color.argb and 0xFFFFFFFFL) or 0xFF000000L
        "$name$FIELD_SEPARATOR${argb.toString(16)}"
    }

/** 行表解码：空名、缺字段、坏十六进制或越界色值的行逐条跳过；整体为 null 时回退空表 */
internal fun decodeSavedCourseColors(raw: String?): List<SavedCourseColor> =
    raw.orEmpty()
        .lineSequence()
        .mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val separator = line.indexOf(FIELD_SEPARATOR)
            if (separator <= 0) return@mapNotNull null
            val name = line.substring(0, separator).trim()
            val argb = line.substring(separator + 1)
                .toLongOrNull(16)
                ?.takeIf { it in 1L..0xFFFFFFFFL }
            if (name.isEmpty() || argb == null) {
                null
            } else {
                SavedCourseColor(name, argb or 0xFF000000L)
            }
        }
        .toList()
