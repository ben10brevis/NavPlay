# Project-specific ProGuard rules for composeApp Android release builds.

# Keep useful metadata for crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata/signatures needed by reflection/generics-heavy libraries.
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses
-keepattributes EnclosingMethod
-keepattributes RuntimeVisibleAnnotations

# Ktor / Supabase client stack (runtime reflective paths in serializers/plugins).
-keepclassmembers class io.github.jan.supabase.** {
    <init>(...);
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class io.github.jan.supabase.serializer.** { *; }
-keep class io.ktor.client.engine.okhttp.** { *; }
-keepclassmembers class io.ktor.** {
    <init>(...);
}
-dontwarn io.ktor.**

# Keep @Serializable models and generated serializers.
-keep,includedescriptorclasses class com.nuvio.app.**$$serializer { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * extends kotlinx.serialization.KSerializer { *; }

-keepclassmembers class com.nuvio.app.features.catalog.CatalogTargetKind {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Avoid R8 merging/optimizing the stream badge chip used in lazy stream rows.
-keep class com.nuvio.app.features.streams.StreamBadgeChipKt { *; }
-keep class com.nuvio.app.features.streams.StreamBadgeChipSize { *; }
-keep class com.nuvio.app.features.streams.StreamBadgeChipDefaults { *; }

-keep class com.nuvio.app.features.streams.StreamsScreenKt { *; }
-keep class com.nuvio.app.features.streams.StreamsScreenKt$* { *; }

# Avoid R8 producing verifier-invalid bytecode for the large player composable.
-keep class com.nuvio.app.features.player.PlayerScreenKt { *; }
-keep class com.nuvio.app.features.player.PlayerScreenKt$* { *; }

# QuickJS plugin runtime is dynamic; keep runtime and plugin bridge entrypoints.
-keep class com.dokar.quickjs.** { *; }
-keepclassmembers class com.nuvio.app.features.plugins.** {
    <init>(...);
    public *;
}

# CloudStream (.cs3) DEX extension runtime and compatibility stubs.
# JSR-223 is a JVM-only optional Rhino integration; Android uses Rhino's direct API.
-dontwarn javax.script.**
# java.beans is not part of Android's runtime; Rhino references it only from
# its optional JavaBeans-to-JSON conversion adapter.
-dontwarn java.beans.**
-keep class com.lagradost.** { *; }
-keep interface com.lagradost.** { *; }
-dontwarn com.lagradost.**
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**

# P2P runtime and Nuvio Engine JNI bridge. Native libraries are not processed
# by R8, but their Kotlin/JNI wrapper classes and native method names must stay stable.
-keepclasseswithmembernames class com.nuvio.app.features.p2p.** {
    native <methods>;
}
-keepclassmembers class com.nuvio.app.features.p2p.** {
    <init>(...);
    public *;
}
-keepclasseswithmembernames class com.nuvio.engine.** {
    native <methods>;
}
-keepclassmembers class com.nuvio.engine.** {
    <init>(...);
    public *;
}
-keep interface com.nuvio.engine.** { *; }

-keep class androidx.work.impl.WorkDatabase_Impl { *; }

# Media3 / ExoPlayer classes from local AAR decoders and stock modules.
-dontwarn androidx.media3.**
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }
-keep class com.google.android.exoplayer2.** { *; }
-keep interface com.google.android.exoplayer2.** { *; }

-keep class is.xyz.mpv.** { *; }
-keep interface is.xyz.mpv.** { *; }

# Common optional security providers used by okhttp on some devices.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Audio Sync speech recognition uses JNI to read configuration fields by name.
-keep class com.k2fsa.sherpa.onnx.** {
    <fields>;
    <init>(...);
}
-keepclasseswithmembernames class com.k2fsa.sherpa.onnx.** {
    native <methods>;
}
-keep interface com.k2fsa.sherpa.onnx.** { *; }
