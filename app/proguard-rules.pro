# kotlinx.serialization keeps its own serializers via the compiler plugin;
# preserve @Serializable model classes and their companion fields.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.droidrate.app.data.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
