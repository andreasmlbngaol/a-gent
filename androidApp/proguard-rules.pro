# AGent release ProGuard / R8 rules
# Kotlin Toolchain applies proguard-android-optimize.txt automatically for release builds.

# Preserve readable line numbers and source names in crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization runtime and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.andreasmlbngaol.agent.data.model.**$$serializer { *; }
-keepclassmembers class id.andreasmlbngaol.agent.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class id.andreasmlbngaol.agent.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Ktor optional platform integrations not used on Android
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
-dontwarn javax.annotation.**
