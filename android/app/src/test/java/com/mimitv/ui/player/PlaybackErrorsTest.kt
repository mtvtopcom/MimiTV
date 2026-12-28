package com.mimitv.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * [isRejectedByServer] 单元测试
 * 覆盖源站以 HTTP 4xx 拒绝请求（链接过期）与其他播放错误的区分
 */
@OptIn(UnstableApi::class)
class PlaybackErrorsTest {

    private companion object {
        const val BAD_REQUEST = 400
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val LAST_CLIENT_ERROR = 499
        const val INTERNAL_SERVER_ERROR = 500
        const val SERVICE_UNAVAILABLE = 503
    }

    /**
     * JVM 单元测试里 android.net.Uri 只是桩（Uri.EMPTY 为 null），无法构造 DataSpec；
     * 被测逻辑不读取它，借助泛型擦除传入 null
     */
    @Suppress("UNCHECKED_CAST")
    private fun <T> nullPlaceholder(): T = null as T

    /** 构造因源站返回 [responseCode] 而失败的播放错误 */
    private fun httpError(responseCode: Int): PlaybackException {
        val cause = HttpDataSource.InvalidResponseCodeException(
            responseCode,
            "Response code: $responseCode",
            null,
            emptyMap(),
            nullPlaceholder<DataSpec>(),
            ByteArray(0)
        )
        return PlaybackException(cause.message, cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
    }

    @Test
    fun `源站返回400时视为被拒绝`() {
        assertTrue(isRejectedByServer(httpError(BAD_REQUEST)))
    }

    @Test
    fun `源站返回403时视为被拒绝`() {
        assertTrue(isRejectedByServer(httpError(FORBIDDEN)))
    }

    @Test
    fun `4xx 范围内的其他状态码都视为被拒绝`() {
        assertTrue(isRejectedByServer(httpError(NOT_FOUND)))
        assertTrue(isRejectedByServer(httpError(LAST_CLIENT_ERROR)))
    }

    @Test
    fun `源站返回5xx时不视为被拒绝`() {
        assertFalse(isRejectedByServer(httpError(INTERNAL_SERVER_ERROR)))
        assertFalse(isRejectedByServer(httpError(SERVICE_UNAVAILABLE)))
    }

    @Test
    fun `网络中断等非HTTP状态错误不视为被拒绝`() {
        val error = PlaybackException(
            "timeout",
            IOException("timeout"),
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        )

        assertFalse(isRejectedByServer(error))
    }

    @Test
    fun `没有底层原因的错误不视为被拒绝`() {
        val error = PlaybackException("decoder", null, PlaybackException.ERROR_CODE_DECODING_FAILED)

        assertFalse(isRejectedByServer(error))
    }
}
