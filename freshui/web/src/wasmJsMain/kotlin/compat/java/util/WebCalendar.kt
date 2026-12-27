package java.util

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Web 兼容垫片：freshui 的 `BottomDateSelectCard` 只在两处用 JDK 日历——
 * `GregorianCalendar().isLeapYear(year)` 与 `Calendar.getInstance()` 取今天。
 * wasmJs 没有 `java.util.Calendar`，这里提供同名最小实现（只覆盖调用到的成员），
 * 今天的日期按 UTC 从系统时钟换算成公历年月日。
 */
class GregorianCalendar {
    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
}

/**
 * Web 兼容垫片：`BottomDateSelectCard` 用 `TimeZone.getDefault().getOffset(now)` 把当前时刻
 * 折算成本地日。与 [Calendar] 的 UTC 口径保持一致，偏移恒为 0。
 */
class TimeZone private constructor() {
    fun getOffset(millis: Long): Int = 0

    companion object {
        private val utc = TimeZone()

        fun getDefault(): TimeZone = utc
    }
}

class Calendar internal constructor(
    private val year: Int,
    /** 与 java.util.Calendar 一致：0 = 一月。 */
    private val month: Int,
    private val dayOfMonth: Int,
) {
    fun get(field: Int): Int = when (field) {
        YEAR -> year
        MONTH -> month
        DAY_OF_MONTH -> dayOfMonth
        else -> 0
    }

    companion object {
        const val YEAR: Int = 1
        const val MONTH: Int = 2
        const val DAY_OF_MONTH: Int = 5

        fun getInstance(): Calendar = todayUtc()
    }
}

@OptIn(ExperimentalTime::class)
private fun todayUtc(): Calendar {
    val epochSeconds: Long = Clock.System.now().epochSeconds
    val epochDays = (epochSeconds + 86_400L) / 86_400L
    return civilFromEpochDays(epochDays)
}

/** Howard Hinnant 的 civil_from_days：epoch 天数 → 公历 (年, 月 1..12, 日)。 */
private fun civilFromEpochDays(epochDays: Long): Calendar {
    val z = epochDays + 719468L
    val era = (if (z >= 0) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
    val y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = doy - (153L * mp + 2L) / 5L + 1L
    val m = if (mp < 10L) mp + 3L else mp - 9L
    val year = if (m <= 2L) y + 1L else y
    return Calendar(year.toInt(), m.toInt() - 1, d.toInt())
}
