# Keep JNI bridge methods called by librustify_mobile.so
-keep class io.github.abrammaged.rustify.RustifyBridge { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
