# The native entry point must keep its exact JVM name: the Rust symbol is
# Java_com_litapp_core_Native_call.
-keep class com.litapp.core.Native {
    public static java.lang.String call(java.lang.String);
}

# Kotlin metadata used by the Compose runtime.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
