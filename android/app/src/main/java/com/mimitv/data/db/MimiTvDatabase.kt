package com.mimitv.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * MimiTV 本地 SQLite 数据库
 *
 * 用于缓存文章详情数据（分类、描述、图片链接、视频链接），
 * 避免每次进入都重复抓取已访问过的详情页；v4 起按内容源隔离；
 * v5 起缓存各内容源的二级分类导航
 */
@Database(
    entities = [CachedArticleEntity::class, SourceCategoryEntity::class],
    version = 5,
    exportSchema = false
)
abstract class MimiTvDatabase : RoomDatabase() {

    /** 文章缓存 DAO */
    abstract fun cachedArticleDao(): CachedArticleDao

    /** 二级分类导航 DAO */
    abstract fun sourceCategoryDao(): SourceCategoryDao

    companion object {
        private const val DB_NAME = "mimitv_cache.db"

        /**
         * v2 → v3：新增 videos 列保存文章内的全部视频
         * 旧数据该列为空字符串，表示只保存过第一个视频，打开详情或后台缓存时会重新抓取补全
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_articles ADD COLUMN videos TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v3 → v4：新增 source 列，联合主键 (source, relative_path)；既有数据归属 example
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_articles_new (
                        source TEXT NOT NULL,
                        relative_path TEXT NOT NULL,
                        title TEXT NOT NULL DEFAULT '',
                        cover_image TEXT NOT NULL DEFAULT '',
                        author TEXT NOT NULL DEFAULT '',
                        publish_date TEXT NOT NULL DEFAULT '',
                        category TEXT NOT NULL,
                        description TEXT NOT NULL,
                        images TEXT NOT NULL,
                        video_url TEXT NOT NULL,
                        video_type TEXT NOT NULL,
                        videos TEXT NOT NULL DEFAULT '',
                        cached_at INTEGER NOT NULL,
                        PRIMARY KEY(source, relative_path)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO cached_articles_new (
                        source, relative_path, title, cover_image, author, publish_date,
                        category, description, images, video_url, video_type, videos, cached_at
                    )
                    SELECT
                        'example', relative_path, title, cover_image, author, publish_date,
                        category, description, images, video_url, video_type, videos, cached_at
                    FROM cached_articles
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE cached_articles")
                db.execSQL("ALTER TABLE cached_articles_new RENAME TO cached_articles")
            }
        }

        /**
         * v4 → v5：新增 source_categories 表保存各内容源的二级分类导航；文章缓存不变
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS source_categories (
                        source TEXT NOT NULL,
                        path TEXT NOT NULL,
                        name TEXT NOT NULL,
                        sort_order INTEGER NOT NULL,
                        cached_at INTEGER NOT NULL,
                        PRIMARY KEY(source, path)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: MimiTvDatabase? = null

        /**
         * 获取数据库单例
         * @param context Application Context
         */
        fun getInstance(context: Context): MimiTvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MimiTvDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
