# Future You ProGuard Rules

# Keep Hilt generated code
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.HiltAndroidApp { *; }

# Keep Room entities
-keep class com.yash.futureyou.data.local.entity.** { *; }

# Keep RevenueCat
-keep class com.revenuecat.purchases.** { *; }

# Keep Firebase
-keep class com.google.firebase.** { *; }

# Keep Coil
-keep class coil3.** { *; }

# Keep Kotlin serialization
-keep class kotlinx.serialization.** { *; }

# Keep Parcelize
-keep class * implements android.os.Parcelable { *; }

# Keep Compose
-keep class androidx.compose.** { *; }
-keep class kotlin.coroutines.** { *; }

# Keep Media3
-keep class androidx.media3.** { *; }

# Keep WorkManager
-keep class androidx.work.** { *; }

# Keep DataStore
-keep class androidx.datastore.** { *; }