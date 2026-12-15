package android.provider

import android.content.ContentResolver

/**
 * Web 兼容垫片：`rememberSystemAnimationsEnabled` 在 API 26 以下才回退读
 * `Settings.Global.ANIMATOR_DURATION_SCALE`。Web 侧 `Build.VERSION.SDK_INT = 34` 走
 * `ValueAnimator.areAnimatorsEnabled()` 分支，这里仅满足编译与旧分支签名。
 */
object Settings {
    object Global {
        const val ANIMATOR_DURATION_SCALE: String = "animator_duration_scale"

        fun getFloat(resolver: ContentResolver, name: String, defValue: Float): Float = defValue
    }
}
