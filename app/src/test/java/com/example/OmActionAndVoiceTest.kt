package com.example

import com.example.ai.AutomationStep
import com.example.ai.AutomationStepType
import com.example.call.OmCallAgentManager
import com.example.data.ApiKeyVault
import com.example.data.WakeSensitivity
import com.example.security.OmDeviceSecurityManager
import com.example.voice.OmHindiSpeechNormalizer
import com.example.voice.OmShakeDetector
import com.example.voice.OmVoiceCatalog
import com.example.voice.OmVoiceCategory
import com.example.voice.ShakeSensitivity
import com.example.voice.WakePhraseMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OmActionAndVoiceTest {

    @Test
    fun `wake phrase matcher handles hey om hindi and rejects ambient words`() {
        assertTrue(WakePhraseMatcher.matchesWakePhrase("Hey Om", WakeSensitivity.BALANCED))
        assertTrue(WakePhraseMatcher.matchesWakePhrase("हे ओम", WakeSensitivity.STRICT))
        assertFalse(WakePhraseMatcher.matchesWakePhrase("Just testing audio", WakeSensitivity.STRICT))
        assertFalse(WakePhraseMatcher.matchesWakePhrase("Let's go home now", WakeSensitivity.BALANCED))
        assertFalse(WakePhraseMatcher.matchesWakePhrase("Hi mom okay home", WakeSensitivity.BALANCED))

        assertFalse(WakePhraseMatcher.passesNoiseGate(0.5f, WakeSensitivity.BALANCED, noiseGateEnabled = true))
        assertTrue(WakePhraseMatcher.passesNoiseGate(3.2f, WakeSensitivity.BALANCED, noiseGateEnabled = true))
        assertTrue(WakePhraseMatcher.passesNoiseGate(0.2f, WakeSensitivity.BALANCED, noiseGateEnabled = false))

        val trailing = WakePhraseMatcher.extractCommandAfterWake(
            "Hey Om open WhatsApp and send Hi to Brother",
            WakeSensitivity.BALANCED
        )
        assertEquals("open WhatsApp and send Hi to Brother", trailing)
    }

    @Test
    fun `voice catalog provides all four categories and normalizes hindi speech`() {
        val presets = OmVoiceCatalog.curatedPresets
        assertTrue(presets.any { it.category == OmVoiceCategory.INDIAN_MALE })
        assertTrue(presets.any { it.category == OmVoiceCategory.INDIAN_FEMALE })
        assertTrue(presets.any { it.category == OmVoiceCategory.MALE })
        assertTrue(presets.any { it.category == OmVoiceCategory.FEMALE })
        assertTrue(presets.size >= 12)

        val normalized = OmHindiSpeechNormalizer.normalizeForSpeech(
            "Done boss. YouTube complete ho gaya",
            allowHindiNormalization = true
        )
        assertTrue(normalized.contains("डन बॉस"))
        assertTrue(normalized.contains("YouTube"))
        assertTrue(normalized.contains("कम्पलीट हो गया"))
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
        val masked = ApiKeyVault.maskKey("demo_gemini_key_1234567890_ok")
        assertTrue(masked.startsWith("demo"))
        assertTrue(masked.endsWith("0_ok"))
        assertTrue(masked.contains("•"))
        assertFalse(masked.contains("1234567890"))
    }

    @Test
    fun `lock screen command policy permits safe utilities and blocks sensitive calls and apps`() {
        assertTrue(OmDeviceSecurityManager.isPlanPermittedWhileLocked(emptyList()))
        assertTrue(
            OmDeviceSecurityManager.isPlanPermittedWhileLocked(
                listOf(
                    AutomationStep(AutomationStepType.READ_NOTIFICATIONS, "Read notifications"),
                    AutomationStep(AutomationStepType.TOGGLE_FLASHLIGHT, "Flashlight on")
                )
            )
        )
        assertFalse(
            OmDeviceSecurityManager.isPlanPermittedWhileLocked(
                listOf(
                    AutomationStep(
                        stepType = AutomationStepType.AI_VOICE_CALL,
                        description = "Call Papa ji",
                        targetHints = listOf("Papa ji"),
                        inputText = "Main abhi bahar hoon"
                    )
                )
            )
        )
        assertFalse(
            OmDeviceSecurityManager.isPlanPermittedWhileLocked(
                listOf(AutomationStep(AutomationStepType.OPEN_APP, "Open WhatsApp", packageName = "com.whatsapp"))
            )
        )
    }

    @Test
    fun `ai calling agent builds honest ai intro identity confirmation and exact message`() {
        val intro = OmCallAgentManager.buildIntroAndIdentityPrompt(userDisplayName = "OM", contactName = "Papa")
        assertTrue(intro.contains("automated AI assistant"))
        assertTrue(intro.contains("OM ke Papa"))
        assertTrue(intro.contains("Kya meri baat"))

        val delivery = OmCallAgentManager.buildUserMessagePrompt(
            userDisplayName = "OM",
            messageToDeliver = "Main abhi bahar hoon aur ghar nahi aa paunga"
        )
        assertTrue(delivery.contains("OM abhi bahar hain"))
        assertTrue(delivery.contains("Main abhi bahar hoon aur ghar nahi aa paunga"))
    }

    @Test
    fun `shake thresholds increase cleanly from high to low sensitivity`() {
        assertTrue(ShakeSensitivity.HIGH.gThreshold < ShakeSensitivity.MEDIUM.gThreshold)
        assertTrue(ShakeSensitivity.MEDIUM.gThreshold < ShakeSensitivity.LOW.gThreshold)
        assertFalse(OmShakeDetector::class.java.simpleName.isBlank())
    }

    @Test
    fun `elevenlabs voice preset and scribe url and noise filter behave accurately`() {
        assertEquals("elevenlabs:jjObdSBxCdXSCA8AtQ8j", OmVoiceCatalog.DEFAULT_VOICE_ID)
        val elevenPreset = OmVoiceCatalog.findOption("elevenlabs:jjObdSBxCdXSCA8AtQ8j", OmVoiceCatalog.curatedPresets)
        assertEquals("elevenlabs:jjObdSBxCdXSCA8AtQ8j", elevenPreset.id)
        assertTrue(elevenPreset.displayName.contains("ElevenLabs"))

        val scribeUrl = com.example.voice.OmElevenLabsSttClient.buildRealtimeUrl(
            modelId = "scribe_v3_live",
            languageCode = "hi"
        )
        assertTrue(scribeUrl.startsWith("wss://api.elevenlabs.io/v1/speech-to-text/realtime"))
        assertTrue(scribeUrl.contains("model_id=scribe_v3_live"))
        assertTrue(scribeUrl.contains("language_code=hi"))
        assertTrue(scribeUrl.contains("audio_format=pcm_16000"))

        val quietSamples = ShortArray(160) { 12 }
        val loudSamples = ShortArray(160) { 6500 }
        val quietDb = com.example.voice.OmElevenLabsSttClient.computeRmsDbfs(quietSamples, quietSamples.size)
        val loudDb = com.example.voice.OmElevenLabsSttClient.computeRmsDbfs(loudSamples, loudSamples.size)
        assertTrue(quietDb < -50f)
        assertTrue(loudDb > -25f)
        assertFalse(
            com.example.voice.OmElevenLabsSttClient.passesBackgroundFilter(
                quietDb,
                noiseGateEnabled = true,
                sensitivity = WakeSensitivity.BALANCED
            )
        )
        assertTrue(
            com.example.voice.OmElevenLabsSttClient.passesBackgroundFilter(
                loudDb,
                noiseGateEnabled = true,
                sensitivity = WakeSensitivity.BALANCED
            )
        )
    }
}
