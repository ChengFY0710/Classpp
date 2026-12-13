package com.fangyi.freshui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 拖动选中的状态机（[PressDragSelection]）：
 *
 * - 触点没离开起始目标 → 不激活，松手交给目标自己的 clickable（否则一次点按会被执行两次）；
 * - 离开起始目标（含滑到间隙 / 容器内边距的 -1）→ 激活，高亮与执行都归内容层的手势；
 * - 激活后**不回退**：出去又滑回起始目标再松手，仍由本手势执行——那时起始目标的 clickable
 *   已经因越界 Cancel，若这里再交还给它，这一轮就会整段丢失；
 * - 落点是否置灰、是否在退场期，由调用方再判一次（这里只管几何落点）。
 */
class PressDragSelectionTest {

    @Test
    fun tapInPlaceStaysWithClickable() {
        val selection = PressDragSelection(initialKey = 2)
        selection.move(2)
        selection.move(2)
        assertFalse(selection.activated)
        assertNull(selection.releaseTarget())
    }

    @Test
    fun draggingToAnotherTargetTakesOver() {
        val selection = PressDragSelection(initialKey = 2)
        selection.move(2)
        selection.move(3)
        assertTrue(selection.activated)
        assertEquals(3, selection.releaseTarget())
    }

    @Test
    fun returningToInitialTargetStillTakesOver() {
        val selection = PressDragSelection(initialKey = 2)
        selection.move(0)
        selection.move(2)
        assertTrue(selection.activated)
        assertEquals(2, selection.releaseTarget())
    }

    @Test
    fun slidingOffAllTargetsKeepsActivationButNoTarget() {
        val selection = PressDragSelection(initialKey = 1)
        selection.move(-1)
        assertTrue(selection.activated)
        assertEquals(-1, selection.releaseTarget())
    }
}
