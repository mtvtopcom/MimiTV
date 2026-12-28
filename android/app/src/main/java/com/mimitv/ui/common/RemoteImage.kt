package com.mimitv.ui.common

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mimitv.ui.theme.DarkSurfaceVariant
import com.mimitv.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private const val TAG = "RemoteImage"

/** 区分重试请求的参数名（不参与缓存键，仅用于让 Compose 重新发起请求） */
private const val RETRY_PARAMETER_KEY = "retry_count"

/** 图片加载失败后的最大自动重试次数 */
internal const val IMAGE_MAX_RETRY_COUNT = 2

/** 首次重试前的等待时间（毫秒），之后每次重试按倍数递增 */
internal const val IMAGE_RETRY_BASE_DELAY_MS = 1_500L

/** 占位提示文字字号 */
private val PLACEHOLDER_TEXT_SIZE = 11.sp

/** 图片加载状态 */
private enum class ImageLoadState { LOADING, LOADED, FAILED }

/**
 * 计算第 [retryCount] + 1 次重试前的等待时间
 * @param retryCount 已经重试的次数（首次重试传 0）
 * @return 等待毫秒数，随重试次数线性递增
 */
internal fun imageRetryDelayMs(retryCount: Int): Long {
    require(retryCount >= 0) { "retryCount 不能为负数: $retryCount" }
    return IMAGE_RETRY_BASE_DELAY_MS * (retryCount + 1)
}

/**
 * 网络图片
 * 在 Coil 之上增加：加载中占位底色、失败自动重试（最多 [IMAGE_MAX_RETRY_COUNT] 次）、
 * 重试仍失败时显示"图片加载失败"，避免出现无法判断状态的空白区域。
 * 地址为空（文章没有封面/图片）时不发起请求，只显示占位底色。
 *
 * @param url 图片地址（加密图片由全局 ImageLoader 的解密拦截器还原）
 * @param contentDescription 无障碍描述
 * @param contentScale 图片缩放方式
 * @param modifier 外层容器修饰符（尺寸、裁剪等）
 */
@Composable
fun RemoteImage(
    url: String,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    if (url.isBlank()) {
        ImagePlaceholder(showFailure = false, modifier = modifier)
    } else {
        LoadableImage(
            url = url,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

/**
 * 带重试的图片加载：加载中和失败时覆盖占位底色，加载成功后移除
 */
@Composable
private fun LoadableImage(
    url: String,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier
) {
    val context = LocalContext.current
    var retryCount by remember(url) { mutableIntStateOf(0) }
    var loadState by remember(url) { mutableStateOf(ImageLoadState.LOADING) }

    val request = remember(url, retryCount) {
        ImageRequest.Builder(context)
            .data(url)
            .setParameter(RETRY_PARAMETER_KEY, retryCount, memoryCacheKey = null)
            .build()
    }

    LaunchedEffect(url, loadState, retryCount) {
        if (loadState == ImageLoadState.FAILED && retryCount < IMAGE_MAX_RETRY_COUNT) {
            delay(imageRetryDelayMs(retryCount))
            retryCount += 1
            loadState = ImageLoadState.LOADING
        }
    }

    Box(modifier = modifier) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = contentScale,
            onSuccess = { loadState = ImageLoadState.LOADED },
            onError = { state ->
                Log.w(TAG, "图片加载失败(第${retryCount + 1}次): $url — ${state.result.throwable.message}")
                loadState = ImageLoadState.FAILED
            },
            modifier = Modifier.fillMaxSize()
        )
        if (loadState != ImageLoadState.LOADED) {
            ImagePlaceholder(
                showFailure = loadState == ImageLoadState.FAILED && retryCount >= IMAGE_MAX_RETRY_COUNT,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 图片占位：深灰底色，需要时居中显示"图片加载失败"
 *
 * @param showFailure 是否显示失败提示
 * @param modifier 外层修饰符
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ImagePlaceholder(showFailure: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(DarkSurfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (showFailure) {
            Text(text = "图片加载失败", color = TextSecondary, fontSize = PLACEHOLDER_TEXT_SIZE)
        }
    }
}
