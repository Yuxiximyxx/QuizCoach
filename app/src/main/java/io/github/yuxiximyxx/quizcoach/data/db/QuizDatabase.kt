package io.github.yuxiximyxx.quizcoach.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        QuizSetEntity::class,
        QuestionEntity::class,
        ExamSessionEntity::class,
        AnswerRecordEntity::class,
        WrongQuestionEntity::class,
        TutorChatMessageEntity::class,
    ],
    version = 1,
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
        @Volatile
        private var instance: QuizDatabase? = null

        fun getInstance(context: Context): QuizDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuizDatabase::class.java,
                    "quiz_coach.db",
                ).build().also { instance = it }
            }
        }
    }
}
