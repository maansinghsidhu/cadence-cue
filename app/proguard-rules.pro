# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.northfield.cadencecue.**$$serializer { *; }
-keepclassmembers class com.northfield.cadencecue.** { *** Companion; }
-keepclasseswithmembers class com.northfield.cadencecue.** { kotlinx.serialization.KSerializer serializer(...); }

# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Google Play Billing v8
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.android.billingclient.**

# Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Firebase AI Logic & Firestore
-keepattributes Signature
-keepclassmembers class com.northfield.cadencecue.data.** { *; }

# Glance AppWidget
-keep class com.northfield.cadencecue.superpower.** { *; }
