# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.yuxiximyxx.quizcoach.**$$serializer { *; }
-keepclassmembers class io.github.yuxiximyxx.quizcoach.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.yuxiximyxx.quizcoach.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Tink / EncryptedSharedPreferences
-dontwarn com.google.crypto.tink.**
