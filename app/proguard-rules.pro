# ProGuard / R8 optimization rules for X Customization

-optimizationpasses 5
-allowaccessmodification

# Keep Room Database entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.Dao *;
}

# Keep Kotlin Serialization models & NavKeys
-keepattributes Signature, InnerClasses, EnclosingMethod
-keep @kotlinx.serialization.Serializable class *

# Keep Android Services & Receivers
-keep class com.sabid.xcustomization.service.** { *; }
-keep class com.sabid.xcustomization.vibrate.** { *; }
-keep class com.sabid.xcustomization.receiver.** { *; }
