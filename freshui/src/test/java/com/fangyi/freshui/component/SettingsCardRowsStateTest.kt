package com.fangyi.freshui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 设置卡行增删配对的守卫（[SettingsCardRowsState.reconcile] 的纯 JVM 契约）：
 * - 行数不变：按位置原地刷新，不产生入场/退场；
 * - 行数变化：按 label 配对稳定行（组合状态随条目 id 保留），未配对的旧行原位退场
 *   （中间行不移到底部）、未配对的新项在目标位置入场；
 * - 谢幕期间加回同一行：复用条目反向续播，不重复入场；
 * - 退场行只在「已隐去且非入场摆渡中」时被收回。
 */
class SettingsCardRowsStateTest {

    private data class Item(val label: String, val payload: Int = 0)

    private fun stateOf(vararg items: Item): SettingsCardRowsState<Item> =
        SettingsCardRowsState<Item> { it.label }.apply { seed(items.toList()) }

    private fun SettingsCardRowsState<Item>.labels(): List<String> = rows.map { it.label }

    @Test
    fun seededRowsLandAtFullHeight() {
        val state = stateOf(Item("A"), Item("B"))
        state.rows.forEach {
            assertEquals(1f, it.fraction.value, 0f)
            assertTrue(it.visible)
            assertFalse(it.enterPending)
        }
    }

    @Test
    fun sameSizeChangeUpdatesInPlaceWithoutStructuralAnimation() {
        val state = stateOf(Item("A"), Item("B"))
        val before = state.rows.toList()

        state.reconcile(listOf(Item("A", payload = 1), Item("B")))

        assertEquals(before, state.rows.toList())
        before.forEach {
            assertTrue(it.visible)
            assertFalse(it.enterPending)
        }
        assertEquals(1, state.rows[0].item.payload)
    }

    @Test
    fun contentEqualsKeepsDisplaySnapshotButRefreshesLatestItem() {
        val first = Item("A", payload = 1)
        val state = stateOf(first)
        val entry = state.rows[0]

        // 展示内容等价：不写展示快照（不触发该行重组），但 latestItem 刷新供回调读取
        val second = Item("A", payload = 1)
        state.reconcile(listOf(second)) { _, _ -> true }
        assertSame(first, entry.item)
        assertSame(second, entry.latestItem)
        assertSame(second, entry.latest())

        // 展示内容变化：写回展示快照
        val third = Item("A", payload = 2)
        state.reconcile(listOf(third)) { old, new -> old.payload == new.payload }
        assertSame(third, entry.item)
        assertSame(third, entry.latestItem)
    }

    @Test
    fun sizeChangeRefreshesLatestItemForKeptRowsOnly() {
        val first = Item("A", payload = 1)
        val state = stateOf(first)
        val entry = state.rows[0]

        val updated = Item("A", payload = 2)
        val added = Item("B", payload = 3)
        state.reconcile(listOf(updated, added)) { _, _ -> true }

        assertSame(first, entry.item)
        assertSame(updated, entry.latestItem)
        assertEquals(3, state.rows[1].latestItem.payload)
        assertSame(added, state.rows[1].item)
    }

    @Test
    fun appendedRowEntersPendingAtTail() {
        val state = stateOf(Item("A"), Item("B"))
        val keptA = state.rows[0]
        val keptB = state.rows[1]

        state.reconcile(listOf(Item("A"), Item("B"), Item("C")))

        assertEquals(listOf("A", "B", "C"), state.labels())
        assertSame(keptA, state.rows[0])
        assertSame(keptB, state.rows[1])
        val added = state.rows[2]
        assertFalse(added.visible)
        assertTrue(added.enterPending)
        assertEquals(0f, added.fraction.value, 0f)
    }

    @Test
    fun removedMiddleRowStaysInPlaceForItsExit() {
        val state = stateOf(Item("A"), Item("B"), Item("C"))
        val keptA = state.rows[0]
        val exitingB = state.rows[1]
        val keptC = state.rows[2]

        state.reconcile(listOf(Item("A"), Item("C")))

        // B 原位谢幕（不挪到底部），C 保持在 B 之后，收拢时才会上移
        assertEquals(listOf("A", "B", "C"), state.labels())
        assertSame(keptA, state.rows[0])
        assertSame(exitingB, state.rows[1])
        assertSame(keptC, state.rows[2])
        assertFalse(exitingB.visible)
    }

    @Test
    fun removedHeadAndTailRowsExitInPlace() {
        val head = stateOf(Item("A"), Item("B"))
        head.reconcile(listOf(Item("B")))
        assertEquals(listOf("A", "B"), head.labels())
        assertFalse(head.rows[0].visible)
        assertTrue(head.rows[1].visible)

        val tail = stateOf(Item("A"), Item("B"))
        tail.reconcile(listOf(Item("A")))
        assertEquals(listOf("A", "B"), tail.labels())
        assertTrue(tail.rows[0].visible)
        assertFalse(tail.rows[1].visible)
    }

    @Test
    fun consecutiveRemovedRowsKeepTheirOldOrder() {
        val state = stateOf(Item("A"), Item("B"), Item("C"), Item("D"))

        state.reconcile(listOf(Item("A"), Item("D")))

        assertEquals(listOf("A", "B", "C", "D"), state.labels())
        assertFalse(state.rows[1].visible)
        assertFalse(state.rows[2].visible)
    }

    @Test
    fun addedRowInsertsAtItsTargetPosition() {
        val state = stateOf(Item("A"), Item("C"))
        val keptC = state.rows[1]

        state.reconcile(listOf(Item("A"), Item("B"), Item("C")))

        assertEquals(listOf("A", "B", "C"), state.labels())
        assertTrue(state.rows[1].enterPending)
        assertSame(keptC, state.rows[2])
    }

    @Test
    fun reAddDuringExitReusesTheEntry() {
        val state = stateOf(Item("A"), Item("B"))
        val originalB = state.rows[1]
        state.reconcile(listOf(Item("A")))
        assertFalse(originalB.visible)

        state.reconcile(listOf(Item("A"), Item("B")))

        assertSame(originalB, state.rows[1])
        assertTrue(originalB.visible)
        assertFalse(originalB.enterPending)
    }

    @Test
    fun duplicateLabelsMatchInOldOrder() {
        val state = stateOf(Item("A"), Item("A"))
        val first = state.rows[0]
        val second = state.rows[1]

        state.reconcile(listOf(Item("A")))

        assertSame(first, state.rows[0])
        assertTrue(first.visible)
        assertSame(second, state.rows[1])
        assertFalse(second.visible)
    }

    @Test
    fun pruneSkipsPendingRowAndCollectsExitedRow() {
        val state = stateOf(Item("A"))
        state.reconcile(listOf(Item("A"), Item("B")))
        val added = state.rows[1]
        state.prune(added)
        assertEquals(listOf("A", "B"), state.labels())

        added.enterPending = false
        added.visible = false
        state.prune(added)
        assertEquals(listOf("A"), state.labels())
    }
}
