# StudioLite R8 / ProGuard rules (compatible with R8 full mode).

# Preserve line numbers for readable crash stack traces without leaking source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class com.example.data.local.*_Impl { *; }

# Keep enum values used by Room/DataStore string serialization
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# DataStore Preferences / Protobuf lite & OkHttp optional platform warnings
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Keep Retrofit/OkHttp runtime reflection metadata safe under R8 full mode
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
