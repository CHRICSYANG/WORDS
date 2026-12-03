package com.vocabtrainer.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @Test
    fun migrate1To2_keepsRowsAndAddsDefaults() {
        createV1Database(TEST_DB, withRow = true)

        val db = openV2(TEST_DB)
        runBlocking {
            val row = db.reviewDao().find("w1")
            assertNotNull(row)
            assertEquals("apple", row!!.english)
            assertEquals("苹果", row.meaning)
            assertEquals(3, row.stage)
            assertEquals(20261201, row.dueDate)
            assertEquals(2, row.wrongCount)
            assertEquals(0, row.correctCount)
            assertEquals(0, row.reviewCount)
            assertFalse(row.mastered)
            assertFalse(row.shortTermPending)

            db.reviewDao().upsertFavorite(Favorite("w1", 20261203))
            assertEquals(20261203, db.reviewDao().findFavorite("w1")!!.addedAt)

            db.reviewDao().insertStatIfAbsent(DailyStat(20261203, 0, 0))
            db.reviewDao().addStat(20261203, 1, 2)
            val stat = db.reviewDao().observeStats().first().single()
            assertEquals(20261203, stat.date)
            assertEquals(1, stat.learned)
            assertEquals(2, stat.reviewed)
        }
        db.close()
    }

    @Test
    fun migrate1To2_validationPassesForEmptyV1() {
        createV1Database(TEST_DB, withRow = false)
        val db = openV2(TEST_DB)
        runBlocking {
            assertTrue(db.reviewDao().observeAll().first().isEmpty())
        }
        db.close()
    }

    private fun openV2(name: String): AppDatabase = Room.databaseBuilder(
        ApplicationProvider.getApplicationContext(),
        AppDatabase::class.java,
        name
    ).addMigrations(AppDatabase.MIGRATION_1_2).build()

    private fun createV1Database(name: String, withRow: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(name)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(V1_CREATE_TABLE)
                    db.execSQL(
                        "CREATE TABLE IF NOT EXISTS room_master_table " +
                            "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
                    )
                    db.execSQL(
                        "INSERT OR REPLACE INTO room_master_table (id,identity_hash) " +
                            "VALUES(42, '$V1_IDENTITY_HASH')"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        helper.writableDatabase.use { db ->
            if (withRow) {
                db.execSQL(
                    "INSERT INTO review_words " +
                        "(wordId, unitNo, english, meaning, stage, dueDate, lastReviewed, wrongCount, addedAt) " +
                        "VALUES ('w1', 3, 'apple', '苹果', 3, 20261201, 20261130, 2, 20261101)"
                )
            }
        }
        helper.close()
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
        const val V1_IDENTITY_HASH = "43a31190e7c931153d731b4d7595a914"
        const val V1_CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS `review_words` (`wordId` TEXT NOT NULL, " +
                "`unitNo` INTEGER NOT NULL, `english` TEXT NOT NULL, `meaning` TEXT NOT NULL, " +
                "`stage` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL, " +
                "`lastReviewed` INTEGER NOT NULL, `wrongCount` INTEGER NOT NULL, " +
                "`addedAt` INTEGER NOT NULL, PRIMARY KEY(`wordId`))"
    }
}
