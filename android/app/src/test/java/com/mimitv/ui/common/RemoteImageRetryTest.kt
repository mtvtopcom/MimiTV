package com.mimitv.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 图片加载重试策略单元测试
 * 覆盖重试等待时间递增和参数校验
 */
class RemoteImageRetryTest {

    @Test
    fun `重试等待时间随次数线性递增`() {
        assertEquals(IMAGE_RETRY_BASE_DELAY_MS, imageRetryDelayMs(0))
        assertEquals(IMAGE_RETRY_BASE_DELAY_MS * 2, imageRetryDelayMs(1))
        assertEquals(IMAGE_RETRY_BASE_DELAY_MS * 3, imageRetryDelayMs(2))
    }

    @Test
    fun `最大重试次数为正数`() {
        assertTrue(IMAGE_MAX_RETRY_COUNT > 0)
    }

    @Test
    fun `重试次数为负数时抛出异常`() {
        assertThrows(IllegalArgumentException::class.java) { imageRetryDelayMs(-1) }
    }
}
