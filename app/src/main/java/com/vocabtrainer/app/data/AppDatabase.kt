package com.vocabtrainer.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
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
    val addedAt: Int
)

data class UnitCount(
    val unitNo: Int,
    val count: Int
)

@Dao
interface ReviewDao {

    @Query("SELECT * FROM review_words ORDER BY dueDate ASC, unitNo ASC, wordId ASC")
    fun observeAll(): Flow<List<ReviewWord>>

    @Query("SELECT * FROM review_words WHERE dueDate <= :today ORDER BY dueDate ASC, stage ASC")
    suspend fun dueWords(today: Int): List<ReviewWord>

    @Query("SELECT unitNo, COUNT(*) AS count FROM review_words GROUP BY unitNo")
    fun observeCountsByUnit(): Flow<List<UnitCount>>

    @Query("SELECT * FROM review_words WHERE wordId = :wordId")
    suspend fun find(wordId: String): ReviewWord?

    @Upsert
    suspend fun upsert(word: ReviewWord)

    @Query("DELETE FROM review_words WHERE wordId = :wordId")
    suspend fun delete(wordId: String)
}

@Database(entities = [ReviewWord::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun reviewDao(): ReviewDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vocab.db"
                ).build().also { instance = it }
            }
    }
}
