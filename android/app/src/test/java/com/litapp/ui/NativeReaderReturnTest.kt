package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeReaderReturnTest {
    @Test
    fun readerReturnsToTheOriginatingListEvenAfterContentsOrFind() {
        for (route in listOf(Route.CategoryFeed, Route.Search, Route.Library, Route.Details)) {
            val origin = readerReturnRoute(route, Route.Browse)
            assertEquals(route, origin)
            assertEquals(route, readerReturnRoute(Route.Contents, origin))
            assertEquals(route, readerReturnRoute(Route.Find, origin))
            assertEquals(route, readerReturnRoute(Route.ReaderSettings, origin))
        }
    }
}
