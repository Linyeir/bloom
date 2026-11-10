# kotlinx.serialization: keep the model classes and their generated serializers
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class net.linyeir.bloom.**$$serializer { *; }
-keepclassmembers class net.linyeir.bloom.** { *** Companion; }
-keepclasseswithmembers class net.linyeir.bloom.** { kotlinx.serialization.KSerializer serializer(...); }
