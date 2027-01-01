# Thunder Files ProGuard Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.bindasb.thunderfiles.model.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn com.hierynomus.**
-dontwarn org.apache.commons.**
-dontwarn com.jcraft.jsch.**
