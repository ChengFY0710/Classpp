package com.fangyi.classpp.ui.settings

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/** 用户命名的自定义主题色；[seed] 即浅色档主色（与选色卡保存时的草稿色一致） */
data class SavedAccentColor(
    val name: String,
    val seed: Color,
)

/**
 * 已保存自定义主题色的持久化：SharedPreferences 单键存行表，每行「名称 + ARGB」。
 *
 * 名称由单行输入弹卡产生、不含换行；编码时防御性收掉行内分隔符，解码跳过损坏行，
 * 无法识别的记录整体回退空表——与主题色偏好一样，版本回退或外部损坏不崩溃。
 */
object SavedAccentColorsPreferences {
    private const val FILE_NAME = "saved_accent_colors"
    private const val KEY_COLORS = "colors"

    fun load(context: Context): List<SavedAccentColor> =
        decodeSavedAccentColors(
            context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
                .getString(KEY_COLORS, null),
        )

    fun add(context: Context, color: SavedAccentColor) {
        save(context, load(context) + color)
    }

    fun save(context: Context, colors: List<SavedAccentColor>) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COLORS, encodeSavedAccentColors(colors))
            .apply()
    }
}

private const val ENTRY_SEPARATOR = '\n'
private const val FIELD_SEPARATOR = '\u001F'

/** 行表编码：`名称 + FIELD_SEPARATOR + ARGB 十六进制`，行间换行；名称内的分隔符收成空格 */
internal fun encodeSavedAccentColors(colors: List<SavedAccentColor>): String =
    colors.joinToString(ENTRY_SEPARATOR.toString()) { color ->
        val name = color.name
            .replace(ENTRY_SEPARATOR, ' ')
            .replace(FIELD_SEPARATOR, ' ')
        val argb = color.seed.copy(alpha = 1f).toArgb().toUInt().toString(16)
        "$name$FIELD_SEPARATOR$argb"
    }

/** 行表解码：空名、缺字段、坏十六进制的行逐条跳过；整体为 null 时回退空表 */
internal fun decodeSavedAccentColors(raw: String?): List<SavedAccentColor> =
    raw.orEmpty()
        .lineSequence()
        .mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val separator = line.indexOf(FIELD_SEPARATOR)
            if (separator <= 0) return@mapNotNull null
            val name = line.substring(0, separator).trim()
            val argb = line.substring(separator + 1).toUIntOrNull(16)?.toInt()
            if (name.isEmpty() || argb == null) {
                null
            } else {
                SavedAccentColor(name, Color(argb or (0xFF shl 24)))
            }
        }
        .toList()
