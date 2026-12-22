# Preserve Android IME Service and Activities
-keep public class com.sajidalam.cboard.ime.CBoardService { *; }
-keep public class com.sajidalam.cboard.ui.** { *; }

# Keep data models used internally
-keepclassmembers class com.sajidalam.cboard.data.** { *; }

# Strip verbose debug logs in release builds for security & privacy
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
