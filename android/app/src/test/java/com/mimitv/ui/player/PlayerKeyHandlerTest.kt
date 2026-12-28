package com.mimitv.ui.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放器遥控器按键处理单元测试
 * 覆盖左/右键（长按始终为快进/快退）、确认键（播放暂停/倍速/切换视频）、返回键和恢复播放判断，
 * 上/下键点击切换视频（按住不放只切一次），以及播放完毕自动连播的判断
 */
class PlayerKeyHandlerTest {

    private val multiVideoItems = buildControlItems(videoCount = 3)

    /** 记录快进/快退偏移的容器 */
    private val seekOffsets = mutableListOf<Long>()
    private val recordSeek: (Long) -> Unit = { seekOffsets.add(it) }

    /** 记录确认键触发的各类动作 */
    private var togglePlayPauseCount = 0
    private val selectedSpeeds = mutableListOf<Float>()
    private val switchDirections = mutableListOf<Int>()

    private fun confirm(controls: PlayerControlsState) = handleConfirmKey(
        controls = controls,
        onTogglePlayPause = { togglePlayPauseCount++ },
        onSpeedSelected = { selectedSpeeds.add(it) },
        onSwitchVideo = { switchDirections.add(it) }
    )

    private fun visibleControls(items: List<ControlItem> = multiVideoItems): PlayerControlsState =
        PlayerControlsState(items).also { it.show() }

    @Test
    fun `控制条隐藏时每次按下左右键都快退快进`() {
        val controls = PlayerControlsState(multiVideoItems)

        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 3, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 5, onSeek = recordSeek)

        assertEquals(
            listOf(-SEEK_INCREMENT_MS, -SEEK_INCREMENT_MS, SEEK_INCREMENT_MS, SEEK_INCREMENT_MS),
            seekOffsets
        )
    }

    @Test
    fun `控制条隐藏时抬起左右键不触发快进快退`() {
        val controls = PlayerControlsState(multiVideoItems)

        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)

        assertTrue(seekOffsets.isEmpty())
    }

    @Test
    fun `控制条显示时单击左右键只移动选中项不快进快退`() {
        val controls = visibleControls()
        val playPauseIndex = multiVideoItems.indexOf(ControlItem.PlayPause)

        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)
        assertEquals(playPauseIndex - 1, controls.focusedIndex)

        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)
        assertEquals(playPauseIndex, controls.focusedIndex)

        assertTrue(seekOffsets.isEmpty())
    }

    @Test
    fun `控制条显示时长按右键快进且松开后不移动选中项`() {
        val controls = visibleControls()
        val focusedIndexBefore = controls.focusedIndex

        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 1, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = true, repeatCount = 2, onSeek = recordSeek)
        assertTrue(controls.isDirectionKeyHeld)
        handleDirectionKey(controls, DIRECTION_RIGHT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)

        assertEquals(listOf(SEEK_INCREMENT_MS, SEEK_INCREMENT_MS), seekOffsets)
        assertEquals(focusedIndexBefore, controls.focusedIndex)
        assertFalse(controls.isDirectionKeyHeld)
    }

    @Test
    fun `选中上一个或下一个视频按钮时长按左右键仍是快退快进而不切换视频`() {
        val controls = visibleControls()
        // 选中项移动到"上一个视频"按钮
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)
        val previousButtonIndex = multiVideoItems.indexOf(ControlItem.PreviousVideo)
        assertEquals(previousButtonIndex, controls.focusedIndex)

        // 长按左键：快退，选中项不变
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 0, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = true, repeatCount = 1, onSeek = recordSeek)
        handleDirectionKey(controls, DIRECTION_LEFT, isKeyDown = false, repeatCount = 0, onSeek = recordSeek)

        assertEquals(listOf(-SEEK_INCREMENT_MS), seekOffsets)
        assertEquals(previousButtonIndex, controls.focusedIndex)
        assertTrue(switchDirections.isEmpty())
    }

    @Test
    fun `控制条隐藏时确认键切换播放并显示控制条`() {
        val controls = PlayerControlsState(multiVideoItems)

        confirm(controls)

        assertEquals(1, togglePlayPauseCount)
        assertTrue(controls.isVisible)
    }

    @Test
    fun `控制条显示且选中播放暂停时确认键只切换播放`() {
        val controls = visibleControls()

        confirm(controls)

        assertEquals(1, togglePlayPauseCount)
        assertTrue(selectedSpeeds.isEmpty())
        assertTrue(switchDirections.isEmpty())
    }

    @Test
    fun `控制条显示且选中上一个视频按钮时确认键请求切换到上一个`() {
        val controls = visibleControls()
        controls.moveFocus(DIRECTION_LEFT)

        confirm(controls)

        assertEquals(listOf(DIRECTION_LEFT), switchDirections)
        assertEquals(0, togglePlayPauseCount)
    }

    @Test
    fun `控制条显示且选中下一个视频按钮时确认键请求切换到下一个`() {
        val controls = visibleControls()
        controls.moveFocus(DIRECTION_RIGHT)

        confirm(controls)

        assertEquals(listOf(DIRECTION_RIGHT), switchDirections)
        assertEquals(0, togglePlayPauseCount)
    }

    @Test
    fun `控制条显示且选中倍速档位时确认键应用该倍速`() {
        val controls = visibleControls()
        // 播放暂停 → 下一个视频 → 1× → 1.2×
        repeat(3) { controls.moveFocus(DIRECTION_RIGHT) }

        confirm(controls)

        assertEquals(listOf(PLAYBACK_SPEED_OPTIONS[1]), selectedSpeeds)
    }

    @Test
    fun `控制条显示时返回键只关闭控制条并继续播放`() {
        val controls = visibleControls()
        var resumeCount = 0
        var exitCount = 0

        handleBackKey(controls, onResumePlayback = { resumeCount++ }, onExit = { exitCount++ })

        assertFalse(controls.isVisible)
        assertEquals(1, resumeCount)
        assertEquals(0, exitCount)
    }

    @Test
    fun `控制条隐藏时返回键退出播放器`() {
        val controls = PlayerControlsState(multiVideoItems)
        var resumeCount = 0
        var exitCount = 0

        handleBackKey(controls, onResumePlayback = { resumeCount++ }, onExit = { exitCount++ })

        assertEquals(0, resumeCount)
        assertEquals(1, exitCount)
    }

    @Test
    fun `连续按两次返回键先关闭控制条再退出播放器`() {
        val controls = visibleControls()
        var exitCount = 0

        handleBackKey(controls, onResumePlayback = {}, onExit = { exitCount++ })
        assertEquals(0, exitCount)
        handleBackKey(controls, onResumePlayback = {}, onExit = { exitCount++ })

        assertEquals(1, exitCount)
    }

    @Test
    fun `暂停状态下关闭控制条需要恢复播放`() {
        assertTrue(shouldResumePlayback(playWhenReady = false, playbackState = Player.STATE_READY))
        assertTrue(shouldResumePlayback(playWhenReady = false, playbackState = Player.STATE_BUFFERING))
    }

    @Test
    fun `正在播放或已播放结束时关闭控制条不需要恢复播放`() {
        assertFalse(shouldResumePlayback(playWhenReady = true, playbackState = Player.STATE_READY))
        assertFalse(shouldResumePlayback(playWhenReady = false, playbackState = Player.STATE_ENDED))
        assertFalse(shouldResumePlayback(playWhenReady = true, playbackState = Player.STATE_ENDED))
    }

    @Test
    fun `点击上键立即切换到上一个视频`() {
        handleVideoSwitchKey(DIRECTION_UP, isKeyDown = true, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })

        assertEquals(listOf(DIRECTION_UP), switchDirections)
    }

    @Test
    fun `点击下键立即切换到下一个视频`() {
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })

        assertEquals(listOf(DIRECTION_DOWN), switchDirections)
    }

    @Test
    fun `抬起上下键不切换视频`() {
        handleVideoSwitchKey(DIRECTION_UP, isKeyDown = false, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = false, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })

        assertTrue(switchDirections.isEmpty())
    }

    @Test
    fun `按住上下键不放只切换一次`() {
        // 按下立即切换一次，后续长按重复事件全部忽略
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 1, onSwitchVideo = { switchDirections.add(it) })
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 2, onSwitchVideo = { switchDirections.add(it) })
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 3, onSwitchVideo = { switchDirections.add(it) })
        handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = false, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })

        assertEquals(listOf(DIRECTION_DOWN), switchDirections)
    }

    @Test
    fun `连续点击下键逐个切换视频`() {
        repeat(3) {
            handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = true, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })
            handleVideoSwitchKey(DIRECTION_DOWN, isKeyDown = false, repeatCount = 0, onSwitchVideo = { switchDirections.add(it) })
        }

        assertEquals(listOf(DIRECTION_DOWN, DIRECTION_DOWN, DIRECTION_DOWN), switchDirections)
    }

    @Test
    fun `非结束状态或暂停状态不自动播放下一个`() {
        assertFalse(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_READY, currentIndex = 0, videoCount = 3))
        assertFalse(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_BUFFERING, currentIndex = 0, videoCount = 3))
        assertFalse(shouldAutoPlayNext(playWhenReady = false, playbackState = Player.STATE_ENDED, currentIndex = 0, videoCount = 3))
    }

    @Test
    fun `播放完毕且还有下一个视频时自动连播`() {
        assertTrue(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_ENDED, currentIndex = 0, videoCount = 3))
        assertTrue(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_ENDED, currentIndex = 1, videoCount = 3))
    }

    @Test
    fun `最后一个视频或只有一个视频时播完不连播`() {
        assertFalse(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_ENDED, currentIndex = 2, videoCount = 3))
        assertFalse(shouldAutoPlayNext(playWhenReady = true, playbackState = Player.STATE_ENDED, currentIndex = 0, videoCount = 1))
    }
}
