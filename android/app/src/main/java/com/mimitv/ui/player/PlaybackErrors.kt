package com.mimitv.ui.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource

/** 源站拒绝请求时返回的 HTTP 状态码范围（4xx） */
private val HTTP_CLIENT_ERROR_CODES = 400..499

/**
 * 判断播放错误是否因源站以 HTTP 4xx 拒绝了请求
 * 带时效签名的视频链接过期后，源站对播放列表请求返回 400/403，重新抓取视频链接即可恢复播放
 *
 * @param error 播放器抛出的错误
 * @return true 表示值得刷新视频链接后重试；网络中断、解码失败、5xx 等其他错误返回 false
 */
@OptIn(UnstableApi::class)
internal fun isRejectedByServer(error: PlaybackException): Boolean {
    val httpError = error.cause as? HttpDataSource.InvalidResponseCodeException ?: return false
    return httpError.responseCode in HTTP_CLIENT_ERROR_CODES
}
