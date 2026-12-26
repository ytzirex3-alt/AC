# Floating Auto Writer - R8 / ProGuard keep rules

-keep class com.example.FloatingAutoWriterApp { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.service.** { *; }
-keep class com.example.data.** { *; }

# Keep AccessibilityService, InputMethodService & Service subclasses
-keep public class * extends android.accessibilityservice.AccessibilityService
-keep public class * extends android.inputmethodservice.InputMethodService
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver

# DataStore & Kotlin Coroutines safety
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn java.lang.instrument.ClassFileTransformer
-dontwarn sun.misc.Signal
