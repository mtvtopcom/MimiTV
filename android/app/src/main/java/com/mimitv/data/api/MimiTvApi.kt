package com.mimitv.data.api

import com.mimitv.data.model.ArticleDetail
import com.mimitv.data.model.CategoriesResponse
import com.mimitv.data.model.PaginatedResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * MimiTV API 接口定义
 * 通过 Retrofit 与 Python 后端通信
 */
interface MimiTvApi {

    /**
     * 获取文章列表
     * @param page 页码
     * @param pageSize 每页数量
     * @param category 分类过滤
     * @param keyword 关键词搜索
     */
    @GET("/api/articles")
    suspend fun getArticles(
        @Query("page") page: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("category") category: String = "",
        @Query("keyword") keyword: String = ""
    ): PaginatedResponse

    /**
     * 获取文章详情
     * @param archiveId 归档ID
     */
    @GET("/api/articles/{archiveId}")
    suspend fun getArticleDetail(
        @Path("archiveId") archiveId: String
    ): ArticleDetail

    /**
     * 获取所有分类
     */
    @GET("/api/categories")
    suspend fun getCategories(): CategoriesResponse
}
