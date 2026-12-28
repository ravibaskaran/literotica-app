package com.litapp.core

/**
 * The single native entry point. The Rust core answers a JSON request with a
 * JSON reply, so the JNI surface stays one function and all behaviour remains
 * in the core where the host tests can reach it.
 */
object Native {
    init {
        System.loadLibrary("litapp_ffi")
    }

    @JvmStatic
    external fun call(request: String): String?
}
