# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Keep OM Assistant entities, state models, and Room generated classes
-keep class com.example.data.** { *; }
-keep class com.example.ai.** { *; }
-keep class com.example.call.** { *; }
-keep class com.example.voice.** { *; }
-keep class com.example.security.** { *; }

# Keep OkHttp / Okio and suppress harmless annotation warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod

