# ProGuard rules for The Future You Android app

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.HiltAndroidApp { *; }
-keep class * extends dagger.hilt.android.HiltApplication { *; }

# Keep Room entities and DAOs
-keep class com.thefutureyou.app.data.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep DataStore preferences
-keep class androidx.datastore.preferences.** { *; }

# Keep serialization classes
-keep class kotlinx.serialization.** { *; }
-keep class com.thefutureyou.app.**$$serializer { *; }

# Keep Retrofit and Moshi
-keep class com.squareup.retrofit2.** { *; }
-keep class com.squareup.moshi.** { *; }
-keep interface * extends retrofit2.Call { *; }
-keep class * implements retrofit2.Call { *; }
-keep class * extends retrofit2.Converter { *; }
-keep class * extends retrofit2.Converter.Factory { *; }

# Keep OkHttp
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Keep Coil
-keep class coil3.** { *; }
-keep class io.coil.** { *; }

# Keep Lottie
-keep class com.airbnb.lottie.** { *; }

# Keep Media3
-keep class androidx.media3.** { *; }

# Keep CameraX
-keep class androidx.camera.** { *; }

# Keep ML Kit
-keep class com.google.mlkit.** { *; }

# Keep Accompanist
-keep class com.google.accompanist.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }
-keep class androidx.activity.compose.** { *; }
-keep class androidx.lifecycle.viewmodel.compose.** { *; }
-keep class androidx.navigation.compose.** { *; }

# Keep Kotlin coroutines
-keep class kotlinx.coroutines.** { *; }

# Keep application classes
-keep class com.thefutureyou.app.** { *; }
-keep class com.thefutureyou.app.ui.** { *; }
-keep class com.thefutureyou.app.character.** { *; }
-keep class com.thefutureyou.app.sound.** { *; }

# Keep Parcelable and Serializable
-keep class * implements android.os.Parcelable { *; }
-keep class * implements java.io.Serializable { *; }

# Keep enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep R class
-keep class com.thefutureyou.app.R { *; }
-keep class com.thefutureyou.app.R$* { *; }

# Don't warn about missing classes
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.compose.**
-dontwarn com.google.dagger.hilt.**
-dontwarn kotlinx.serialization.**

# Optimize
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*
-optimizationpasses 5