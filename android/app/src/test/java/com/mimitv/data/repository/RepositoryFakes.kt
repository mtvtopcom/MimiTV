package com.mimitv.data.repository

import com.mimitv.data.db.CachedArticleDao
import com.mimitv.data.db.CachedArticleEntity
import com.mimitv.data.db.SourceCategoryDao
import com.mimitv.data.db.SourceCategoryEntity
import java.util.concurrent.CopyOnWriteArrayList

/** 文章缓存内存实现 */
internal class FakeCachedArticleDao : CachedArticleDao {
    val saved = CopyOnWriteArrayList<CachedArticleEntity>()

    override suspend fun findByPath(source: String, relativePath: String) =
        saved.firstOrNull { it.source == source && it.relativePath == relativePath }

    override suspend fun findExistingPaths(source: String, paths: List<String>) =
        saved.filter { it.source == source && it.relativePath in paths }.map { it.relativePath }

    override suspend fun findPathsWithVideos(source: String, paths: List<String>) =
        saved.filter { it.source == source && it.relativePath in paths && it.videos.isNotEmpty() }
            .map { it.relativePath }

    override suspend fun insertOrUpdate(entity: CachedArticleEntity) {
        saved.removeAll { it.source == entity.source && it.relativePath == entity.relativePath }
        saved.add(entity)
    }

    override suspend fun insertAll(entities: List<CachedArticleEntity>) = entities.forEach { insertOrUpdate(it) }

    override suspend fun getAllCategories(source: String) =
        saved.filter { it.source == source && it.category.isNotEmpty() }.map { it.category }.distinct().sorted()

    override suspend fun findByCategory(source: String, category: String) =
        saved.filter { it.source == source && it.category == category }

    override suspend fun findRecent(source: String, limit: Int) =
        saved.filter { it.source == source }.take(limit)

    override suspend fun getCacheCount(source: String) = saved.count { it.source == source }

    override suspend fun clearSource(source: String) {
        saved.removeAll { it.source == source }
    }

    override suspend fun clearAll() {
        saved.clear()
    }
}

/** 二级分类导航缓存内存实现 */
internal class FakeSourceCategoryDao : SourceCategoryDao() {
    private val rows = CopyOnWriteArrayList<SourceCategoryEntity>()

    /** [replaceAll] 被调用的次数 */
    @Volatile
    var replaceCount = 0

    override suspend fun findBySource(source: String) =
        rows.filter { it.source == source }.sortedBy { it.sortOrder }

    override suspend fun findPathByName(source: String, name: String) =
        rows.firstOrNull { it.source == source && it.name == name }?.path

    override suspend fun deleteBySource(source: String) {
        rows.removeAll { it.source == source }
    }

    override suspend fun insertAll(entities: List<SourceCategoryEntity>) {
        rows.addAll(entities)
    }

    override suspend fun replaceAll(source: String, entities: List<SourceCategoryEntity>) {
        replaceCount++
        super.replaceAll(source, entities)
    }
}
