package android.view

/**
 * Web 兼容垫片：`Transitions.rememberDeviceCornerRadius` 通过 `LocalView.current.rootWindowInsets`
 * 读系统机身圆角。浏览器没有该概念：圆角查询恒为 null，调用方回退到 24dp 近似值。
 */
class View {
    val rootWindowInsets: WindowInsets = WindowInsets()
}

class WindowInsets {
    fun getRoundedCorner(position: Int): RoundedCorner? = null
}

class RoundedCorner(val radius: Int) {
    companion object {
        const val POSITION_TOP_LEFT: Int = 0
        const val POSITION_TOP_RIGHT: Int = 1
        const val POSITION_BOTTOM_LEFT: Int = 2
        const val POSITION_BOTTOM_RIGHT: Int = 3
    }
}
