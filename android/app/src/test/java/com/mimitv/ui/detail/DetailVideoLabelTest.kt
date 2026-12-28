package com.mimitv.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 详情页视频播放按钮文字单元测试
 * 覆盖单个视频和多个视频的按钮文案
 */
class DetailVideoLabelTest {

    @Test
    fun `只有一个视频时显示播放视频`() {
        assertEquals("▶ 播放视频", videoPlayLabel(videoIndex = 0, videoCount = 1))
    }

    @Test
    fun `多个视频时依次显示播放1到播放N`() {
        assertEquals(
            listOf("播放1", "播放2", "播放3"),
            (0 until 3).map { videoPlayLabel(videoIndex = it, videoCount = 3) }
        )
    }

    @Test
    fun `视频序号超过九时按实际序号显示`() {
        assertEquals("播放10", videoPlayLabel(videoIndex = 9, videoCount = 10))
    }
}
