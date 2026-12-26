package com.litapp.listen

import org.junit.Assert.assertEquals
import org.junit.Test

class ListenSpeechContractTest {

    @Test
    fun stopResultMapsSuccessToStoppedAndEverythingElseToUncertain() {
        assertEquals(SpeechStopOutcome.Stopped, mapSpeechStopResult(stopResult = 0, successResult = 0))
        assertEquals(SpeechStopOutcome.Uncertain, mapSpeechStopResult(stopResult = -1, successResult = 0))
        assertEquals(SpeechStopOutcome.Uncertain, mapSpeechStopResult(stopResult = 1, successResult = 0))
    }

    @Test
    fun stopCallMapsExceptionsAndMissingEngineToUncertain() {
        assertEquals(
            SpeechStopOutcome.Stopped,
            mapSpeechStopCall(stopCall = { 0 }, successResult = 0),
        )
        assertEquals(
            SpeechStopOutcome.Uncertain,
            mapSpeechStopCall(stopCall = { -1 }, successResult = 0),
        )
        assertEquals(
            SpeechStopOutcome.Uncertain,
            mapSpeechStopCall(stopCall = { error("platform failure") }, successResult = 0),
        )
        assertEquals(
            SpeechStopOutcome.Uncertain,
            mapSpeechStopCall(stopCall = null, successResult = 0),
        )
    }
}
