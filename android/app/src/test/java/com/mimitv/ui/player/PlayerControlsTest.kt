package com.mimitv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放器控制条纯逻辑单元测试
 * 覆盖倍速档位与文案、时间格式、进度比例、控制条选中项（含上一个/下一个视频）、
 * 视频切换序号、确认键动作、控制条状态和快进/快退进度条状态
 */
class PlayerControlsTest {

    private val singleVideoItems = buildControlItems(videoCount = 1)
    private val multiVideoItems = buildControlItems(videoCount = 3)

    @Test
    fun `倍速档位为正常速度加用户指定的八档`() {
        assertEquals(
            listOf(1f, 1.2f, 1.5f, 1.75f, 2f, 2.25f, 2.5f, 3f, 4f),
            PLAYBACK_SPEED_OPTIONS
        )
        assertEquals(1f, DEFAULT_PLAYBACK_SPEED, 0f)
    }

    @Test
    fun `倍速文案整数不带小数位，小数保留实际位数`() {
        assertEquals(
            listOf("1×", "1.2×", "1.5×", "1.75×", "2×", "2.25×", "2.5×", "3×", "4×"),
            PLAYBACK_SPEED_OPTIONS.map { formatPlaybackSpeed(it) }
        )
    }

    @Test
    fun `播放时间不足一小时显示分秒`() {
        assertEquals("00:00", formatPlaybackTime(0L))
        assertEquals("00:59", formatPlaybackTime(59_999L))
        assertEquals("01:05", formatPlaybackTime(65_000L))
        assertEquals("59:59", formatPlaybackTime(3_599_000L))
    }

    @Test
    fun `播放时间满一小时显示时分秒`() {
        assertEquals("1:00:00", formatPlaybackTime(3_600_000L))
        assertEquals("1:02:05", formatPlaybackTime(3_725_000L))
    }

    @Test
    fun `负数时间包含未知时长按零处理`() {
        assertEquals("00:00", formatPlaybackTime(-1L))
        assertEquals("00:00", formatPlaybackTime(Long.MIN_VALUE + 1))
    }

    @Test
    fun `播放进度比例限制在零到一之间`() {
        assertEquals(0f, playbackProgress(0L, 100L), 0f)
        assertEquals(0.5f, playbackProgress(50L, 100L), 0f)
        assertEquals(1f, playbackProgress(150L, 100L), 0f)
        assertEquals(0f, playbackProgress(-10L, 100L), 0f)
    }

    @Test
    fun `总时长未知或为零时进度为零`() {
        assertEquals(0f, playbackProgress(50L, 0L), 0f)
        assertEquals(0f, playbackProgress(50L, Long.MIN_VALUE + 1), 0f)
    }

    @Test
    fun `单个视频的控制条没有上一个下一个按钮`() {
        val expected = listOf(ControlItem.PlayPause) + PLAYBACK_SPEED_OPTIONS.map { ControlItem.Speed(it) }

        assertEquals(expected, singleVideoItems)
        assertEquals(1 + PLAYBACK_SPEED_OPTIONS.size, singleVideoItems.size)
    }

    @Test
    fun `多个视频的控制条依次为上一个播放暂停下一个再接倍速`() {
        val expected = listOf(ControlItem.PreviousVideo, ControlItem.PlayPause, ControlItem.NextVideo) +
            PLAYBACK_SPEED_OPTIONS.map { ControlItem.Speed(it) }

        assertEquals(expected, multiVideoItems)
        assertEquals(3 + PLAYBACK_SPEED_OPTIONS.size, multiVideoItems.size)
    }

    @Test
    fun `没有视频时控制条与单个视频一致`() {
        assertEquals(singleVideoItems, buildControlItems(videoCount = 0))
    }

    @Test
    fun `相邻视频序号向前向后各移动一个`() {
        assertEquals(2, adjacentVideoIndex(currentIndex = 1, videoCount = 4, direction = DIRECTION_RIGHT))
        assertEquals(0, adjacentVideoIndex(currentIndex = 1, videoCount = 4, direction = DIRECTION_LEFT))
    }

    @Test
    fun `相邻视频序号在两端不循环`() {
        assertNull(adjacentVideoIndex(currentIndex = 0, videoCount = 4, direction = DIRECTION_LEFT))
        assertNull(adjacentVideoIndex(currentIndex = 3, videoCount = 4, direction = DIRECTION_RIGHT))
    }

    @Test
    fun `只有一个视频时没有相邻视频`() {
        assertNull(adjacentVideoIndex(currentIndex = 0, videoCount = 1, direction = DIRECTION_LEFT))
        assertNull(adjacentVideoIndex(currentIndex = 0, videoCount = 1, direction = DIRECTION_RIGHT))
    }

    @Test
    fun `选中项向左右移动一格`() {
        val itemCount = multiVideoItems.size

        assertEquals(1, moveControlFocus(0, DIRECTION_RIGHT, itemCount))
        assertEquals(4, moveControlFocus(5, DIRECTION_LEFT, itemCount))
    }

    @Test
    fun `选中项在两端不循环不越界`() {
        val itemCount = multiVideoItems.size

        assertEquals(0, moveControlFocus(0, DIRECTION_LEFT, itemCount))
        assertEquals(itemCount - 1, moveControlFocus(itemCount - 1, DIRECTION_RIGHT, itemCount))
    }

    @Test
    fun `控制条隐藏时确认键切换播放并显示控制条`() {
        assertEquals(
            ConfirmAction.ToggleAndShowControls,
            resolveConfirmAction(controlsVisible = false, items = singleVideoItems, focusedIndex = 0)
        )
        assertEquals(
            ConfirmAction.ToggleAndShowControls,
            resolveConfirmAction(controlsVisible = false, items = multiVideoItems, focusedIndex = 3)
        )
    }

    @Test
    fun `控制条显示且选中播放暂停按钮时确认键切换播放`() {
        val playPauseIndex = multiVideoItems.indexOf(ControlItem.PlayPause)

        assertEquals(
            ConfirmAction.TogglePlayPause,
            resolveConfirmAction(controlsVisible = true, items = multiVideoItems, focusedIndex = playPauseIndex)
        )
        assertEquals(
            ConfirmAction.TogglePlayPause,
            resolveConfirmAction(controlsVisible = true, items = singleVideoItems, focusedIndex = 0)
        )
    }

    @Test
    fun `控制条显示且选中上一个或下一个按钮时确认键切换视频`() {
        assertEquals(
            ConfirmAction.SwitchVideo(DIRECTION_LEFT),
            resolveConfirmAction(
                controlsVisible = true,
                items = multiVideoItems,
                focusedIndex = multiVideoItems.indexOf(ControlItem.PreviousVideo)
            )
        )
        assertEquals(
            ConfirmAction.SwitchVideo(DIRECTION_RIGHT),
            resolveConfirmAction(
                controlsVisible = true,
                items = multiVideoItems,
                focusedIndex = multiVideoItems.indexOf(ControlItem.NextVideo)
            )
        )
    }

    @Test
    fun `控制条显示且选中倍速档位时确认键应用对应倍速`() {
        PLAYBACK_SPEED_OPTIONS.forEach { speed ->
            val multiIndex = multiVideoItems.indexOf(ControlItem.Speed(speed))
            val singleIndex = singleVideoItems.indexOf(ControlItem.Speed(speed))

            assertEquals(
                ConfirmAction.SelectSpeed(speed),
                resolveConfirmAction(controlsVisible = true, items = multiVideoItems, focusedIndex = multiIndex)
            )
            assertEquals(
                ConfirmAction.SelectSpeed(speed),
                resolveConfirmAction(controlsVisible = true, items = singleVideoItems, focusedIndex = singleIndex)
            )
        }
    }

    @Test
    fun `选中项序号越界时按播放暂停处理`() {
        assertEquals(
            ConfirmAction.TogglePlayPause,
            resolveConfirmAction(controlsVisible = true, items = singleVideoItems, focusedIndex = singleVideoItems.size)
        )
        assertEquals(
            ConfirmAction.TogglePlayPause,
            resolveConfirmAction(controlsVisible = true, items = singleVideoItems, focusedIndex = -1)
        )
    }

    @Test
    fun `控制条初始为隐藏且选中播放暂停按钮`() {
        val singleControls = PlayerControlsState()
        val multiControls = PlayerControlsState(multiVideoItems)

        assertFalse(singleControls.isVisible)
        assertEquals(0, singleControls.focusedIndex)
        assertFalse(singleControls.isDirectionKeyHeld)
        assertEquals(multiVideoItems.indexOf(ControlItem.PlayPause), multiControls.focusedIndex)
    }

    @Test
    fun `控制条选中项必须包含播放暂停按钮`() {
        assertThrows(IllegalArgumentException::class.java) {
            PlayerControlsState(listOf(ControlItem.Speed(1f)))
        }
    }

    @Test
    fun `显示控制条时选中项回到播放暂停按钮并记录一次操作`() {
        val controls = PlayerControlsState(multiVideoItems)
        controls.show()
        controls.moveFocus(DIRECTION_RIGHT)
        controls.moveFocus(DIRECTION_RIGHT)
        assertEquals(3, controls.focusedIndex)

        controls.hide()
        val interactionCountBeforeShow = controls.interactionCount
        controls.show()

        assertTrue(controls.isVisible)
        assertEquals(multiVideoItems.indexOf(ControlItem.PlayPause), controls.focusedIndex)
        assertEquals(interactionCountBeforeShow + 1, controls.interactionCount)
    }

    @Test
    fun `多个视频时选中项可从播放暂停向左移到上一个视频并停在最左`() {
        val controls = PlayerControlsState(multiVideoItems)
        controls.show()

        controls.moveFocus(DIRECTION_LEFT)
        assertEquals(multiVideoItems.indexOf(ControlItem.PreviousVideo), controls.focusedIndex)

        controls.moveFocus(DIRECTION_LEFT)
        assertEquals(0, controls.focusedIndex)
    }

    @Test
    fun `隐藏控制条后状态为不可见`() {
        val controls = PlayerControlsState()
        controls.show()

        controls.hide()

        assertFalse(controls.isVisible)
    }

    @Test
    fun `每次操作都会增加操作计数用于重置自动隐藏计时`() {
        val controls = PlayerControlsState()
        controls.show()
        val interactionCountAfterShow = controls.interactionCount

        controls.registerInteraction()
        controls.registerInteraction()

        assertEquals(interactionCountAfterShow + 2, controls.interactionCount)
    }

    @Test
    fun `快进进度条初始为隐藏`() {
        val seekPreview = SeekPreviewState()

        assertFalse(seekPreview.isVisible)
        assertEquals(0, seekPreview.seekCount)
    }

    @Test
    fun `每次快进快退都显示进度条并累加次数用于重置隐藏计时`() {
        val seekPreview = SeekPreviewState()

        seekPreview.show()
        seekPreview.show()

        assertTrue(seekPreview.isVisible)
        assertEquals(2, seekPreview.seekCount)
    }

    @Test
    fun `隐藏快进进度条后状态为不可见`() {
        val seekPreview = SeekPreviewState()
        seekPreview.show()

        seekPreview.hide()

        assertFalse(seekPreview.isVisible)
    }
}
