# Preserve annotations, generics, and inner classes for Room, Hilt, and JSON/backup
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# MuPDF JNI bindings
-keep class com.artifex.mupdf.** { *; }
-dontwarn com.artifex.mupdf.**

# Readium EPUB/MOBI parser
-keep class org.readium.** { *; }
-dontwarn org.readium.**

# Sherpa-ONNX offline TTS JNI bindings
-keep class com.k2fsa.sherpa.onnx.** { *; }

# Room entities, DAOs, and domain models
-keep class com.quillshelf.reader.data.local.database.** { *; }
-keep class com.quillshelf.reader.domain.model.** { *; }
-keep class com.quillshelf.reader.data.backup.** { *; }

# Standard JDK/XML warnings from third-party libraries
-dontwarn javax.xml.**
-dontwarn org.w3c.**
-dontwarn org.xml.**
-dontwarn java.awt.**
-dontwarn sun.misc.**
