# kotlinx.serialization (R8 full mode safe)
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keep,includedescriptorclasses class io.github.yuxiximyxx.quizcoach.data.ai.** { *; }
-keep,includedescriptorclasses class io.github.yuxiximyxx.quizcoach.data.db.OptionItem { *; }
-keep,includedescriptorclasses class io.github.yuxiximyxx.quizcoach.data.db.OptionItem$$serializer { *; }
-keep,includedescriptorclasses class io.github.yuxiximyxx.quizcoach.**$$serializer { *; }
-keepclassmembers class io.github.yuxiximyxx.quizcoach.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.yuxiximyxx.quizcoach.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow { *; }
-keep class io.github.yuxiximyxx.quizcoach.data.db.WrongQuestionDetailRow { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Tink / EncryptedSharedPreferences
-dontwarn com.google.crypto.tink.**
-keep class com.google.crypto.tink.** { *; }
-keep class androidx.security.crypto.** { *; }
