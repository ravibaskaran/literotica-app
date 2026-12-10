package com.litapp.data

/** Audio and poetry are retained locally but hidden from the story-first release UI. */
fun Work.isDeferredMedia(): Boolean =
    contentType.equals("audio", ignoreCase = true) || contentType.equals("poetry", ignoreCase = true)
