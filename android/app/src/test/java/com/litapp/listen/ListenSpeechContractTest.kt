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

    @Test
    fun stopWithoutCreatedOrInitializedQueueIsConfirmedWithoutCallingPlatform() {
        var stopCalls = 0
        val stop = { stopCalls += 1; -1 }

        assertEquals(
            SpeechStopOutcome.Stopped,
            resolveSpeechStopOutcome(
                hasEngine = false,
                initialized = false,
                speechAccepted = false,
                stopCall = stop,
                successResult = 0,
            ),
        )
        assertEquals(
            SpeechStopOutcome.Stopped,
            resolveSpeechStopOutcome(
                hasEngine = true,
                initialized = false,
                speechAccepted = false,
                stopCall = stop,
                successResult = 0,
            ),
        )
        assertEquals(
            SpeechStopOutcome.Stopped,
            resolveSpeechStopOutcome(
                hasEngine = true,
                initialized = true,
                speechAccepted = false,
                stopCall = stop,
                successResult = 0,
            ),
        )
        assertEquals(0, stopCalls)
    }

    @Test
    fun stopAfterAcceptedSpeechUsesPlatformResult() {
        assertEquals(
            SpeechStopOutcome.Stopped,
            resolveSpeechStopOutcome(
                hasEngine = true,
                initialized = true,
                speechAccepted = true,
                stopCall = { 0 },
                successResult = 0,
            ),
        )
        assertEquals(
            SpeechStopOutcome.Uncertain,
            resolveSpeechStopOutcome(
                hasEngine = true,
                initialized = true,
                speechAccepted = true,
                stopCall = { -1 },
                successResult = 0,
            ),
        )
        assertEquals(
            SpeechStopOutcome.Uncertain,
            resolveSpeechStopOutcome(
                hasEngine = true,
                initialized = true,
                speechAccepted = true,
                stopCall = { error("platform failure") },
                successResult = 0,
            ),
        )
    }
}
