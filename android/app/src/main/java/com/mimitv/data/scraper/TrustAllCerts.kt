package com.mimitv.data.scraper

import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * SSL 证书信任工具
 * 用于跳过源站的 SSL 证书校验（该站点证书链不完整）
 * 仅用于爬虫请求，不影响其他网络请求
 */
object TrustAllCerts {

    /** 信任所有证书的 TrustManager */
    private val trustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    /**
     * 创建跳过证书校验的 SSLSocketFactory
     * @return SSLSocketFactory 实例
     */
    fun socketFactory(): SSLSocketFactory {
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        return sslContext.socketFactory
    }
}
