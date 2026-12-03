package com.vocabtrainer.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "review_words")
data class ReviewWord(
    @PrimaryKey val wordId: String,
    val unitNo: Int,
    val english: String,
    val meaning: String,
    val stage: Int,
    val dueDate: Int,
    val lastReviewed: Int,
    val wrongCount: Int,
    @ColumnInfo(defaultValue = "0") val correctCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val reviewCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val mastered: Boolean = false,
    @ColumnInfo(defaultValue = "0") val shortTermPending: Boolean = false,
    val addedAt: Int
)

data class UnitCount(
    val unitNo: Int,
    val count: Int
)

@Entity(tableName = "favorites")
data class Favorite(
    @PrimaryKey val wordId: String,
    val addedAt: Int
)

@Entity(tableName = "daily_stats")
data class DailyStat(
    @PrimaryKey val date: Int,
    val learned: Int,
    val reviewed: Int
) {
    val total: Int
        get() = learned + reviewed
}

@Dao
interface ReviewDao {

    @Query("SELECT * FROM review_words ORDER BY mastered ASC, dueDate ASC, unitNo ASC, wordId ASC")
    fun observeAll(): Flow<List<ReviewWord>>

    @Query("SELECT * FROM review_words WHERE mastered = 0 AND dueDate <= :today ORDER BY shortTermPending DESC, dueDate ASC, stage ASC")
    suspend fun dueWords(today: Int): List<ReviewWord>

    @Query("SELECT * FROM review_words WHERE mastered = 0 ORDER BY dueDate ASC, stage ASC")
    suspend fun reviewPool(): List<ReviewWord>

    @Query("SELECT * FROM review_words WHERE mastered = 0 AND unitNo = :unitNo ORDER BY dueDate ASC, stage ASC")
    suspend fun reviewPoolByUnit(unitNo: Int): List<ReviewWord>

    @Query("SELECT unitNo, COUNT(*) AS count FROM review_words WHERE mastered = 0 GROUP BY unitNo")
    fun observeCountsByUnit(): Flow<List<UnitCount>>

    @Query("SELECT unitNo, COUNT(*) AS count FROM review_words WHERE mastered = 1 GROUP BY unitNo")
    fun observeMasteredByUnit(): Flow<List<UnitCount>>

    @Query("SELECT * FROM review_words WHERE wordId = :wordId")
    suspend fun find(wordId: String): ReviewWord?

    @Upsert
    suspend fun upsert(word: ReviewWord)

    @Query("DELETE FROM review_words WHERE wordId = :wordId")
    suspend fun delete(wordId: String)

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<Favorite>>

    @Query("SELECT * FROM favorites WHERE wordId = :wordId")
    suspend fun findFavorite(wordId: String): Favorite?

    @Upsert
    suspend fun upsertFavorite(favorite: Favorite)

    @Query("DELETE FROM favorites WHERE wordId = :wordId")
    suspend fun deleteFavorite(wordId: String)

    @Query("SELECT * FROM daily_stats ORDER BY date ASC")
    fun observeStats(): Flow<List<DailyStat>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStatIfAbsent(stat: DailyStat)

    @Query("UPDATE daily_stats SET learned = learned + :learned, reviewed = reviewed + :reviewed WHERE date = :date")
    suspend fun addStat(date: Int, learned: Int, reviewed: Int)
}

@Database(
    entities = [ReviewWord::class, Favorite::class, DailyStat::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun reviewDao(): ReviewDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.addColumnIfMissing("review_words", "correctCount", "INTEGER NOT NULL DEFAULT 0")
                db.addColumnIfMissing("review_words", "reviewCount", "INTEGER NOT NULL DEFAULT 0")
                db.addColumnIfMissing("review_words", "mastered", "INTEGER NOT NULL DEFAULT 0")
                db.addColumnIfMissing("review_words", "shortTermPending", "INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `favorites` (" +
                        "`wordId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`wordId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_stats` (" +
                        "`date` INTEGER NOT NULL, `learned` INTEGER NOT NULL, " +
                        "`reviewed` INTEGER NOT NULL, PRIMARY KEY(`date`))"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vocab.db"
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}

private fun SupportSQLiteDatabase.addColumnIfMissing(
    table: String,
    column: String,
    definition: String
) {
    var exists = false
    query("PRAGMA table_info(`$table`)").use { cursor ->
        val nameIndex = cursor.getColumnIndex("name")
        while (cursor.moveToNext()) {
            if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                exists = true
                break
            }
        }
    }
    if (!exists) {
        execSQL("ALTER TABLE `$table` ADD COLUMN `$column` $definition")
    }
}
