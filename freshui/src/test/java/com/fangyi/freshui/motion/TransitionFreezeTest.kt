package com.fangyi.freshui.motion

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖层视差判定与冻结帧重放判定（纯 JVM，不依赖 Compose 运行时）。
 *
 * 关键不变量：拿不准就回退实时绘制——尺寸无效、未录过帧、键或尺寸不匹配一律不重放；
 * 唯一的例外是无元数据的旧顶栏用法（每帧录制，尺寸有效即可重放）。
 */
class TransitionFreezeTest {

    @Test
    fun overlayProgressAtOrBeyondEndpointsIsNotTransforming() {
        assertFalse(isOverlayTransforming(0f, targetVisible = false))
        assertFalse(isOverlayTransforming(1f, targetVisible = false))
        assertFalse(isOverlayTransforming(-0.1f, targetVisible = false))
        assertFalse(isOverlayTransforming(1.1f, targetVisible = false))
    }

    @Test
    fun overlayProgressInsideOpenIntervalIsTransforming() {
        assertTrue(isOverlayTransforming(0.001f, targetVisible = false))
        assertTrue(isOverlayTransforming(0.5f, targetVisible = false))
        assertTrue(isOverlayTransforming(0.999f, targetVisible = false))
    }

    @Test
    fun overlayTargetVisibleAtEndpointZeroIsTransforming() {
        // 进场首帧：visible 翻转时 progress 仍为 0，冻结层必须按转场中处理（重放预热帧）
        assertTrue(isOverlayTransforming(0f, targetVisible = true))
    }

    @Test
    fun overlaySettledIsNotTransformingEvenWhenTargetVisible() {
        // 落定后恢复实时绘制/录制
        assertFalse(isOverlayTransforming(1f, targetVisible = true))
    }

    @Test
    fun overlayClosingFirstFrameIsNotTransforming() {
        // 退场首帧 progress=1：内容与就位帧一致，录一帧等价于重放
        assertFalse(isOverlayTransforming(1f, targetVisible = false))
    }

    @Test
    fun invalidLayerSizeNeverReplays() {
        val frame = FreezeFrame().apply {
            hasFrame = true
            stableKey = "k"
            size = IntSize(100, 80)
        }
        assertFalse(shouldReplayFreeze(layerWidth = 0, layerHeight = 80, frame = frame, stableKey = "k"))
        assertFalse(shouldReplayFreeze(layerWidth = 100, layerHeight = 0, frame = frame, stableKey = "k"))
        assertFalse(shouldReplayFreeze(layerWidth = 0, layerHeight = 0, frame = null, stableKey = Unit))
    }

    @Test
    fun frameLessFreezeReplaysWheneverLayerHasSize() {
        // 顶栏旧行为：不设键、每帧录制，尺寸有效即可重放
        assertTrue(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = null, stableKey = Unit))
    }

    @Test
    fun missingFrameMetadataFallsBackToLiveDraw() {
        assertFalse(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = FreezeFrame(), stableKey = "k"))
    }

    @Test
    fun stableKeyOrSizeMismatchFallsBackToLiveDraw() {
        val frame = FreezeFrame().apply {
            hasFrame = true
            stableKey = "k"
            size = IntSize(100, 80)
        }
        assertFalse(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = frame, stableKey = "other"))
        assertFalse(shouldReplayFreeze(layerWidth = 101, layerHeight = 80, frame = frame, stableKey = "k"))
        assertFalse(shouldReplayFreeze(layerWidth = 100, layerHeight = 81, frame = frame, stableKey = "k"))
    }

    @Test
    fun matchingStableKeyAndSizeReplays() {
        val frame = FreezeFrame().apply {
            hasFrame = true
            stableKey = "k"
            size = IntSize(100, 80)
        }
        assertTrue(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = frame, stableKey = "k"))
    }

    @Test
    fun unstableFullKeyChangeStillReplaysOnStableMatch() {
        // 转场期视差/滚动让完整键逐帧变化，但稳定键不变 → 继续重放，不回退实时绘制
        val frame = FreezeFrame().apply {
            hasFrame = true
            key = "full@scroll0@tilt0"
            stableKey = "stable"
            size = IntSize(100, 80)
        }
        assertTrue(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = frame, stableKey = "stable"))
    }

    @Test
    fun stableKeyMismatchFallsBackToLiveDraw() {
        val frame = FreezeFrame().apply {
            hasFrame = true
            key = "full"
            stableKey = "a"
            size = IntSize(100, 80)
        }
        assertFalse(shouldReplayFreeze(layerWidth = 100, layerHeight = 80, frame = frame, stableKey = "b"))
    }

    @Test
    fun transformingReplaysOnlyWithValidFrame() {
        assertEquals(FreezeDrawAction.Replay, freezeDrawAction(true, true, canReplay = true))
        assertEquals(FreezeDrawAction.Live, freezeDrawAction(true, true, canReplay = false))
    }

    @Test
    fun settledFrameRecordsWhenRecordingAllowed() {
        assertEquals(FreezeDrawAction.Record, freezeDrawAction(false, true, canReplay = false))
        // 静止期 canReplay 不参与决策：键的求值只在转场/录制分支发生
        assertEquals(FreezeDrawAction.Record, freezeDrawAction(false, true, canReplay = true))
    }

    @Test
    fun settledFrameStopsRecordingWhenOverlayHidden() {
        // 覆盖层隐藏：Haze 已卸载，录制会覆盖掉有效的就位帧——只实时绘制
        assertEquals(FreezeDrawAction.Live, freezeDrawAction(false, false, canReplay = true))
    }
}
