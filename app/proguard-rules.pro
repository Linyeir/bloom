# kotlinx.serialization: Modellklassen behalten
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class net.linyeir.bloom.**$$serializer { *; }
-keepclassmembers class net.linyeir.bloom.** { *** Companion; }
-keepclasseswithmembers class net.linyeir.bloom.** { kotlinx.serialization.KSerializer serializer(...); }
