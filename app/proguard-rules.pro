# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class io.github.hesoyam.battery.**$$serializer { *; }
-keepclassmembers class io.github.hesoyam.battery.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Shizuku user service / binder
-keep class rikka.shizuku.** { *; }
-keep class io.github.hesoyam.battery.data.privileged.** { *; }
