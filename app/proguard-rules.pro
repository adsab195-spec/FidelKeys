# Compose + AndroidX ship their own consumer rules. Nothing special needed.
-dontwarn org.jetbrains.annotations.**

# Sherpa JNI resolves Kotlin configuration fields and methods by their original names.
-keep class com.k2fsa.sherpa.onnx.** { *; }
