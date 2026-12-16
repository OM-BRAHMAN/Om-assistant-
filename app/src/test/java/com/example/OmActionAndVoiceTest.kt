package com.example

import com.example.data.ApiKeyVault
import com.example.data.WakeSensitivity
import com.example.voice.WakePhraseMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmActionAndVoiceTest {

    @Test
    fun `wake phrase matcher handles hey om hindi and inline commands`() {
        assertTrue(WakePhraseMatcher.matchesWakePhrase("Hey Om", WakeSensitivity.BALANCED))
        assertTrue(WakePhraseMatcher.matchesWakePhrase("हे ओम", WakeSensitivity.STRICT))
        assertFalse(WakePhraseMatcher.matchesWakePhrase("Just testing audio", WakeSensitivity.STRICT))

        val trailing = WakePhraseMatcher.extractCommandAfterWake(
            "Hey Om open WhatsApp and send Hi to Brother",
            WakeSensitivity.BALANCED
        )
        assertEquals("open WhatsApp and send Hi to Brother", trailing)
    }

    @Test
    fun `emergency stop and confirmation parser behave accurately`() {
        assertTrue(WakePhraseMatcher.isEmergencyStop("OM STOP"))
        assertTrue(WakePhraseMatcher.isEmergencyStop("Hey please om stop right now"))
        assertFalse(WakePhraseMatcher.isEmergencyStop("Open YouTube"))

        assertEquals(true, WakePhraseMatcher.parseConfirmationResponse("Haan bhej do"))
        assertEquals(false, WakePhraseMatcher.parseConfirmationResponse("Nahi cancel karo"))
        assertNull(WakePhraseMatcher.parseConfirmationResponse("Wait a second"))
    }

    @Test
    fun `api key masking hides secret core`() {
        val masked = ApiKeyVault.maskKey("AIzaTestKey1234567890Secret")
        assertTrue(masked.startsWith("AIza"))
        assertTrue(masked.endsWith("cret"))
        assertTrue(masked.contains("•"))
        assertFalse(masked.contains("1234567890"))
    }
}
