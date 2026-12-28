package io.github.yuxiximyxx.quizcoach.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        QuizSetEntity::class,
        QuestionEntity::class,
        ExamSessionEntity::class,
        AnswerRecordEntity::class,
        WrongQuestionEntity::class,
        TutorChatMessageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class QuizDatabase : RoomDatabase() {
    abstract fun quizSetDao(): QuizSetDao
    abstract fun questionDao(): QuestionDao
    abstract fun examSessionDao(): ExamSessionDao
    abstract fun answerRecordDao(): AnswerRecordDao
    abstract fun wrongQuestionDao(): WrongQuestionDao
    abstract fun tutorChatDao(): TutorChatDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE quiz_sets ADD COLUMN pointsPerQuestion REAL NOT NULL DEFAULT 2.5",
                )
                db.execSQL(
                    "ALTER TABLE quiz_sets ADD COLUMN timerLimitMinutes INTEGER NOT NULL DEFAULT 60",
                )
            }
        }

        @Volatile
        private var instance: QuizDatabase? = null

        fun getInstance(context: Context): QuizDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuizDatabase::class.java,
                    "quiz_coach.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
