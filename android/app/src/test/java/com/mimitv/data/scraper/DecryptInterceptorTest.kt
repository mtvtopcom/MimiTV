package com.mimitv.data.scraper

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 图片解密拦截器单元测试
 * 用内存中的假"网络层"返回指定响应，覆盖解密成功、明文直通、解密失败抛出异常和无需处理的请求
 */
class DecryptInterceptorTest {

    private val jpegPlain = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) +
        ByteArray(60) { it.toByte() }
    private val pngPlain = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47) + ByteArray(30)

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec("f5d965df75336270".toByteArray(), "AES"),
            IvParameterSpec("97b60394abc2fbe1".toByteArray())
        )
        return cipher.doFinal(plain)
    }

    /**
     * 构造带解密拦截器的客户端，其后的假网络层固定返回 [code] 和 [body]
     * 响应头故意带上与响应体不一致的 Content-Length，模拟密文长度
     */
    private fun clientReturning(code: Int, body: ByteArray): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(DecryptInterceptor())
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("fake")
                    .header("Content-Length", body.size.toString())
                    .body(body.toResponseBody("binary/octet-stream".toMediaType()))
                    .build()
            }
            .build()

    private fun get(client: OkHttpClient, url: String): Response =
        client.newCall(Request.Builder().url(url).build()).execute()

    @Test
    fun `加密图片被解密并带上正确的类型`() {
        val client = clientReturning(200, encrypt(jpegPlain))

        get(client, "https://pic.encrypted-cdn.example.com/new/2026/12/a.jpg").use { response ->
            assertArrayEquals(jpegPlain, response.body!!.bytes())
            assertEquals("image/jpeg", response.header("Content-Type"))
        }
    }

    @Test
    fun `解密后不再保留密文长度的 Content-Length`() {
        val encrypted = encrypt(jpegPlain)
        val client = clientReturning(200, encrypted)

        get(client, "https://pic.encrypted-cdn.example.com/upload_01/a.jpg").use { response ->
            assertNull(response.header("Content-Length"))
            assertEquals(jpegPlain.size.toLong(), response.body!!.contentLength())
        }
    }

    @Test
    fun `已是明文的 PNG 原样返回并标记为 png`() {
        val client = clientReturning(200, pngPlain)

        get(client, "https://pic.encrypted-cdn.example.com/upload_01/a.png").use { response ->
            assertArrayEquals(pngPlain, response.body!!.bytes())
            assertEquals("image/png", response.header("Content-Type"))
        }
    }

    @Test
    fun `无法解密的数据抛出 IOException 而不是返回无效图片`() {
        val client = clientReturning(200, ByteArray(40) { 9 })

        assertThrows(IOException::class.java) {
            get(client, "https://pic.encrypted-cdn.example.com/new/2026/12/broken.jpg")
        }
    }

    @Test
    fun `响应体为空时抛出 IOException`() {
        val client = clientReturning(200, ByteArray(0))

        assertThrows(IOException::class.java) {
            get(client, "https://pic.encrypted-cdn.example.com/new/2026/12/empty.jpg")
        }
    }

    @Test
    fun `HTTP 错误响应不处理直接返回`() {
        val client = clientReturning(404, "not found".toByteArray())

        get(client, "https://pic.encrypted-cdn.example.com/new/2026/12/missing.jpg").use { response ->
            assertEquals(404, response.code)
            assertEquals("not found", response.body!!.string())
        }
    }

    @Test
    fun `非图片 CDN 域名的响应不做任何处理`() {
        val junk = ByteArray(40) { 9 }
        val client = clientReturning(200, junk)

        get(client, "https://other-site.example.com/static/a.js").use { response ->
            assertArrayEquals(junk, response.body!!.bytes())
            assertEquals(junk.size.toString(), response.header("Content-Length"))
        }
    }
}
