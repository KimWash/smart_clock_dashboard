# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kimwash.smartclock.**$$serializer { *; }
-keepclassmembers class com.kimwash.smartclock.** {
    *** Companion;
}
