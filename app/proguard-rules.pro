# kotlinx.serialization: o app chama os serializadores diretamente, mas estas regras
# garantem que nada do modelo de dados (e do backup) seja removido ou renomeado pelo R8.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class app.meraki.**$$serializer { *; }
-keepclassmembers class app.meraki.** { *** Companion; }
-keepclasseswithmembers class app.meraki.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class app.meraki.core.model.** { *; }
-keep class app.meraki.data.BackupFile { *; }
