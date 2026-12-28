package com.mimitv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * 文章缓存数据访问对象（所有查询均按 source 隔离）
 */
@Dao
interface CachedArticleDao {

    /**
     * 根据源 + 相对路径查询缓存
     * @param source 内容源标识
     * @param relativePath 相对路径
     * @return 缓存实体，不存在返回 null
     */
    @Query("SELECT * FROM cached_articles WHERE source = :source AND relative_path = :relativePath")
    suspend fun findByPath(source: String, relativePath: String): CachedArticleEntity?

    /**
     * 批量查询已缓存的相对路径（限定当前源）
     * @param source 内容源标识
     * @param paths 待查询的路径集合
     * @return 已存在于缓存中的路径列表
     */
    @Query(
        "SELECT relative_path FROM cached_articles " +
            "WHERE source = :source AND relative_path IN (:paths)"
    )
    suspend fun findExistingPaths(source: String, paths: List<String>): List<String>

    /**
     * 批量查询已按多视频逻辑保存完整详情的相对路径
     * @param source 内容源标识
     * @param paths 待查询的路径集合
     * @return 详情已完整保存的路径列表
     */
    @Query(
        "SELECT relative_path FROM cached_articles " +
            "WHERE source = :source AND relative_path IN (:paths) AND videos != ''"
    )
    suspend fun findPathsWithVideos(source: String, paths: List<String>): List<String>

    /**
     * 插入或更新缓存记录
     * 相同 (source, relativePath) 时覆盖旧数据
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: CachedArticleEntity)

    /**
     * 批量插入缓存记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CachedArticleEntity>)

    /**
     * 获取指定源下所有已缓存的不重复分类
     * @param source 内容源标识
     * @return 分类字符串列表
     */
    @Query(
        "SELECT DISTINCT category FROM cached_articles " +
            "WHERE source = :source AND category != '' ORDER BY category"
    )
    suspend fun getAllCategories(source: String): List<String>

    /**
     * 按源 + 分类查询缓存文章，按发布日期倒序
     * @param source 内容源标识
     * @param category 二级分类名称
     * @return 该分类下的所有缓存文章
     */
    @Query(
        "SELECT * FROM cached_articles " +
            "WHERE source = :source AND category = :category " +
            "ORDER BY publish_date DESC, relative_path DESC"
    )
    suspend fun findByCategory(source: String, category: String): List<CachedArticleEntity>

    /**
     * 按发布日期倒序获取指定源最近的缓存文章
     * @param source 内容源标识
     * @param limit 最大返回条数
     * @return 最近缓存的文章列表
     */
    @Query(
        "SELECT * FROM cached_articles WHERE source = :source " +
            "ORDER BY publish_date DESC, relative_path DESC LIMIT :limit"
    )
    suspend fun findRecent(source: String, limit: Int): List<CachedArticleEntity>

    /**
     * 获取指定源的缓存记录数量
     * @param source 内容源标识
     */
    @Query("SELECT COUNT(*) FROM cached_articles WHERE source = :source")
    suspend fun getCacheCount(source: String): Int

    /**
     * 清除指定源的全部缓存
     * @param source 内容源标识
     */
    @Query("DELETE FROM cached_articles WHERE source = :source")
    suspend fun clearSource(source: String)

    /**
     * 清除所有缓存
     */
    @Query("DELETE FROM cached_articles")
    suspend fun clearAll()
}
