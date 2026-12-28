package com.mimitv.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * 二级分类导航数据访问对象（所有查询均按 source 隔离）
 */
@Dao
abstract class SourceCategoryDao {

    /**
     * 按源站导航顺序查询指定源的二级分类
     * @param source 内容源标识
     * @return 二级分类，尚未缓存导航时为空列表
     */
    @Query("SELECT * FROM source_categories WHERE source = :source ORDER BY sort_order")
    abstract suspend fun findBySource(source: String): List<SourceCategoryEntity>

    /**
     * 按分类名称查询列表页路径
     * @param source 内容源标识
     * @param name 分类名称
     * @return 分类列表页的站内路径，名称不在导航中返回 null
     */
    @Query("SELECT path FROM source_categories WHERE source = :source AND name = :name LIMIT 1")
    abstract suspend fun findPathByName(source: String, name: String): String?

    /**
     * 清除指定源的导航
     * @param source 内容源标识
     */
    @Query("DELETE FROM source_categories WHERE source = :source")
    abstract suspend fun deleteBySource(source: String)

    /** 批量插入导航，相同 (source, path) 时覆盖旧数据 */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(entities: List<SourceCategoryEntity>)

    /**
     * 用最新导航整体替换指定源的导航（同一事务内完成，读取方不会看到删了一半的数据）
     * @param source 内容源标识
     * @param entities 最新导航
     */
    @Transaction
    open suspend fun replaceAll(source: String, entities: List<SourceCategoryEntity>) {
        deleteBySource(source)
        insertAll(entities)
    }
}
