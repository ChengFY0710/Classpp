package android.content

import android.hardware.SensorManager

/**
 * Web 兼容垫片：freshui 源码在 `rememberSystemAnimationsEnabled`（读 `contentResolver` 的旧版
 * 系统设置回退）与 `TiltParallaxEffects`（取 `SensorManager`）里触碰 `Context`。
 * 浏览器没有系统动画倍率与重力传感器：动画恒视为开启，传感器管理器不返回任何传感器。
 */
open class Context {
    val contentResolver: ContentResolver = ContentResolver()

    private val preferences = mutableMapOf<String, SharedPreferences>()

    open fun getSystemService(name: String): Any? = when (name) {
        SENSOR_SERVICE -> SensorManager()
        else -> null
    }

    fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        preferences.getOrPut(name) { SharedPreferences() }

    companion object {
        const val SENSOR_SERVICE: String = "sensor"
        const val MODE_PRIVATE: Int = 0
    }
}

/** 占位：仅满足 `Settings.Global.getFloat(context.contentResolver, ...)` 的签名。 */
class ContentResolver

/**
 * Web 兼容垫片：`ThemePreferences` 在 Android 上落 SharedPreferences；网页端不做跨会话持久化，
 * 内存占位保证同样的读写签名可用。
 */
class SharedPreferences {
    private val values = mutableMapOf<String, String?>()

    fun getString(key: String, defValue: String?): String? =
        if (values.containsKey(key)) values[key] else defValue

    fun edit(): Editor = Editor(values)

    class Editor internal constructor(private val values: MutableMap<String, String?>) {
        fun putString(key: String, value: String?): Editor {
            values[key] = value
            return this
        }

        fun apply() = Unit
    }
}
