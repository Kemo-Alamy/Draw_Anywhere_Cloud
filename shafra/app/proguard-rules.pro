# Keep kotlinx serialization models & annotations
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-dontwarn kotlinx.serialization.**

# Keep Shafra data models serialized by Kotlinx Serialization / Firestore
-keepclassmembers class com.shafra.app.feature.dailyriddle.domain.** { *; }
-keep class com.shafra.app.feature.rooms.RoomPlayer { *; }
-keep class com.shafra.app.feature.rooms.ChallengeRoom { *; }
-keep class com.shafra.app.feature.admin.AppConfig { *; }
-keep class com.shafra.app.feature.profile.LeaderboardEntry { *; }

# Keep Firebase, Google Credentials & Play Services safe under R8
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**
-keep class com.google.firebase.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.** { *; }

# Keep coroutines / okhttp / datastore safe
-dontwarn kotlinx.coroutines.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
