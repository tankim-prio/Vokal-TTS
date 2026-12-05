# Project-specific R8 rules. AndroidX and Compose ship their own consumer rules.
# Add keep rules here only when a library or AI runtime requires them (document why).

# sherpa-onnx: the native library reads the Kotlin config classes' fields by name through JNI
# and creates GeneratedAudio objects, so these classes must keep their names and members.
-keep class com.k2fsa.sherpa.onnx.** { *; }

# commons-compress references optional codecs (xz, zstd, brotli, asm) that are not included.
-dontwarn org.tukaani.xz.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
-dontwarn org.osgi.framework.**
