-keep class com.pulseeq.studio.BuildConfig { *; }
-keep class com.pulseeq.studio.PulseEqApp { *; }
-keep class com.pulseeq.studio.MainActivity { *; }
-keep class com.pulseeq.studio.model.** { *; }
-keep class com.pulseeq.studio.data.** { *; }
-keep class com.pulseeq.studio.dsp.** { *; }
-keep class com.pulseeq.studio.service.** { *; }
-keep class com.pulseeq.studio.ui.MainViewModel { *; }
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
