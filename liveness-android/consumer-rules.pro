# Keep passive-liveness-kit public API and Kotlin metadata intact when R8/ProGuard minification is enabled.
-keep class com.passiveliveness.core.** {
    public protected *;
}
-keep enum com.passiveliveness.core.** { *; }

-keep class com.passiveliveness.android.** {
    public protected *;
}
-keep enum com.passiveliveness.android.** { *; }

-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations
