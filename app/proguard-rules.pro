# Project-specific ProGuard rules can be added here when needed.

# Flexmark's BitFieldSet reflects enum constant names at runtime.
# Keep its enum members stable in release builds.
-keepclassmembers enum com.vladsch.flexmark.** {
    *;
}

# PDFBox-Android loads font/encoding tables reflectively at runtime.
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**

# Room + Bundled SQLite JNI bindings (FTS5 seamless memory engine).
-keep class androidx.sqlite.driver.bundled.** { *; }
