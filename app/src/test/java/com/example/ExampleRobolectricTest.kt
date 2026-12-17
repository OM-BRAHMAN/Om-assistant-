package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AutomationStepType
import com.example.ai.GeminiCommandPlanner
import com.example.call.OmCallAgentManager
import com.example.data.ApiKeyVault
import com.example.data.CallTranscriptEntity
import com.example.data.ContactAliasEntity
import com.example.data.MemoryFactEntity
import com.example.data.OmDatabase
import com.example.data.OmLanguageMode
import com.example.data.VoiceShortcutEntity
import com.example.security.OmDeviceSecurityManager
import com.example.voice.OmCommandCoordinator
import com.example.voice.OmShakeDetector
import com.example.voice.ShakeSensitivity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        OmCommandCoordinator.dismissOverlay()
    }

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("OM Assistant", appName)
    }

    @Test
    fun `manifest declares required assistant permissions and services`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES
        )
        val perms = pkgInfo.requestedPermissions.orEmpty().toSet()
        assertTrue(perms.contains(Manifest.permission.RECORD_AUDIO))
        assertTrue(perms.contains(Manifest.permission.FOREGROUND_SERVICE))
        assertTrue(perms.contains(Manifest.permission.FOREGROUND_SERVICE_MICROPHONE))
        assertTrue(perms.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertTrue(perms.contains(Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertTrue(perms.contains(Manifest.permission.WAKE_LOCK))
        assertTrue(perms.contains(Manifest.permission.CALL_PHONE))
        assertTrue(perms.contains(Manifest.permission.READ_CONTACTS))
        assertTrue(perms.contains(Manifest.permission.READ_PHONE_STATE))
        assertTrue(perms.contains(Manifest.permission.USE_BIOMETRIC))

        val serviceNames = pkgInfo.services.orEmpty().map { it.name }.toSet()
        assertTrue(serviceNames.any { it.endsWith("OmWakeForegroundService") })
        assertTrue(serviceNames.any { it.endsWith("OmAccessibilityService") })
        assertTrue(serviceNames.any { it.endsWith("OmNotificationListenerService") })
    }

    @Test
    fun `api key vault stores masks and clears custom gemini key`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = ApiKeyVault(context)
        vault.saveApiKey("demo_gemini_key_1234567890_ok")
        assertEquals("demo_gemini_key_1234567890_ok", vault.getApiKey())
        vault.clearApiKey()
        assertNull(vault.getApiKey())
    }

    @Test
    fun `room database persists aliases memory and shortcuts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = OmDatabase.getInstance(context)
        db.contactAliasDao().upsert(ContactAliasEntity(spokenName = "Brother", targetName = "Rohit Bhai", appHint = "WhatsApp"))
        db.memoryFactDao().upsert(MemoryFactEntity(title = "Language", detail = "Prefers Hinglish", category = "Preference"))
        db.voiceShortcutDao().upsert(VoiceShortcutEntity(triggerPhrase = "Morning mode", expandedCommand = "Read notifications"))

        assertTrue(db.contactAliasDao().getAll().any { it.spokenName == "Brother" })
        assertTrue(db.memoryFactDao().getAll().any { it.title == "Language" })
        assertTrue(db.voiceShortcutDao().getAll().any { it.triggerPhrase == "Morning mode" })
    }

    @Test
    fun `action plan parser reads confirmation gate and learned memory`() {
        val sampleJson = """
            {
              "intentSummary": "Prepare WhatsApp message to Brother",
              "spokenReply": "WhatsApp khol kar Brother ke liye HI message taiyar kar raha hoon.",
              "replyLanguage": "hi-IN",
              "learnedMemoryTitle": "Brother Name",
              "learnedMemoryDetail": "Brother refers to Rohit",
              "steps": [
                {
                  "stepType": "OPEN_APP",
                  "description": "Open WhatsApp",
                  "packageName": "com.whatsapp",
                  "targetHints": ["WhatsApp"]
                },
                {
                  "stepType": "CLICK_TARGET",
                  "description": "Tap Send",
                  "targetHints": ["Send", "SEND_BUTTON"],
                  "requiresConfirmation": true,
                  "confirmationPrompt": "Message taiyar hai. Kya main bhej doon?"
                }
              ]
            }
        """.trimIndent()

        val plan = GeminiCommandPlanner.parseActionPlanJson(sampleJson)
        assertEquals("Prepare WhatsApp message to Brother", plan.intentSummary)
        assertEquals("hi-IN", plan.replyLanguage)
        assertEquals("Brother Name", plan.learnedMemoryTitle)
        assertEquals(2, plan.steps.size)
        assertEquals(AutomationStepType.OPEN_APP, plan.steps[0].stepType)
        assertTrue(plan.steps[1].requiresConfirmation)
        assertEquals("Message taiyar hai. Kya main bhej doon?", plan.steps[1].confirmationPrompt)
    }

    @Test
    fun `hud navigation reaches all main tabs and subscreens`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("jarvis_orb_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_voice_control").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_batayo_voice_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_automation_center").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("flashlight_on_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_ai_brain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_brain_list").performScrollToNode(hasTestTag("open_api_manager_card"))
        composeTestRule.onNodeWithTag("open_api_manager_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("api_manager_list").performScrollToNode(hasTestTag("api_key_input"))
        composeTestRule.onNodeWithTag("api_key_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_brain_list").performScrollToNode(hasTestTag("open_memory_card"))
        composeTestRule.onNodeWithTag("open_memory_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_memory_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_brain_list").performScrollToNode(hasTestTag("open_aliases_card"))
        composeTestRule.onNodeWithTag("open_aliases_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_alias_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_brain_list").performScrollToNode(hasTestTag("open_history_card"))
        composeTestRule.onNodeWithTag("open_history_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_permissions_nav"))
        composeTestRule.onNodeWithTag("settings_permissions_nav").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("grant_mic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("grant_overlay_button").assertIsDisplayed()
    }

    @Test
    fun `floating om popup opens switches languages and dismisses`() {
        assertTrue(OmLanguageMode.entries.size >= 13)
        assertTrue(OmLanguageMode.supportedBcp47Tags.containsAll(listOf("en-IN", "hi-IN", "mr-IN", "ta-IN", "bn-IN")))

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_voice_control").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("preview_floating_card_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("floating_om_popup_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overlay_reply_language_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("overlay_language_picker_row")
            .performScrollToNode(hasTestTag("overlay_lang_chip_hindi"))
        composeTestRule.onNodeWithTag("overlay_lang_chip_hindi").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Reply: Hindi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overlay_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("floating_om_popup_card").assertDoesNotExist()
    }

    @Test
    fun `voice studio filters categories and selects indian female voice`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_voice_control").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("noise_gate_switch"))
        composeTestRule.onNodeWithTag("noise_gate_switch").assertIsDisplayed()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("voice_category_filter_row"))
        composeTestRule.onNodeWithTag("voice_cat_indian_female").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("voice_option_preset:ananya_in_female"))
        composeTestRule.onNodeWithTag("voice_option_preset:ananya_in_female").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("active_voice_banner"))
        composeTestRule.onNodeWithText("Active: Ananya (Indian Female)").assertIsDisplayed()
    }

    @Test
    fun `shake detector requires double spike and enforces cooldown`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var triggers = 0
        val detector = OmShakeDetector(context) { triggers++ }
        detector.configure(enabled = false, sensitivity = ShakeSensitivity.MEDIUM)

        // Resting gravity ~9.8 m/s2 should never trigger
        assertFalse(detector.processSample(0f, 9.8f, 0f, 1000L))
        // Single strong spike alone does not trigger
        assertFalse(detector.processSample(28f, 0f, 0f, 1200L))
        assertEquals(0, triggers)
        // Second strong spike within window triggers once
        assertTrue(detector.processSample(28f, 0f, 0f, 1500L))
        assertEquals(1, triggers)
        // Immediate spikes inside cooldown window are ignored
        assertFalse(detector.processSample(30f, 0f, 0f, 2000L))
        assertFalse(detector.processSample(30f, 0f, 0f, 2300L))
        assertEquals(1, triggers)
    }

    @Test
    fun `room call transcripts persist and delete cleanly and alias resolves phone`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = OmDatabase.getInstance(context)
        db.contactAliasDao().upsert(
            ContactAliasEntity(
                spokenName = "Papa ji",
                targetName = "Papa",
                appHint = "Phone",
                phoneNumber = "+919876543210"
            )
        )

        val resolved = OmCallAgentManager.resolveContact(context, "Papa ji")
        assertEquals("Papa", resolved.contactName)
        assertEquals("+919876543210", resolved.phoneNumber)

        val id = db.callTranscriptDao().insert(
            CallTranscriptEntity(
                contactName = "Papa",
                phoneNumber = "+919876543210",
                deliveredMessage = "Main abhi bahar hoon",
                recipientConfirmed = true,
                transcriptText = "OM AI Assistant: Namaste...\nPapa: Theek hai beta",
                summaryText = "Informed Papa that user is outside.",
                callStatusLabel = "Interaction Complete"
            )
        )
        val all = db.callTranscriptDao().getAll()
        assertTrue(all.any { it.id == id && it.contactName == "Papa" })

        val target = all.first { it.id == id }
        db.callTranscriptDao().delete(target)
        assertFalse(db.callTranscriptDao().getAll().any { it.id == id })
    }

    @Test
    fun `ai voice call action plan parses confirmation and message`() {
        val json = """
            {
              "intentSummary": "AI call to Papa ji",
              "spokenReply": "Papa ji ko call karne se pehle confirm kar raha hoon.",
              "replyLanguage": "hi-IN",
              "steps": [
                {
                  "stepType": "AI_VOICE_CALL",
                  "description": "Call Papa ji and deliver outside message",
                  "targetHints": ["Papa ji"],
                  "inputText": "Main abhi bahar hoon aur ghar nahi aa paunga",
                  "requiresConfirmation": true,
                  "confirmationPrompt": "Kya main Papa ji ko call karke yeh message de doon?"
                }
              ]
            }
        """.trimIndent()

        val plan = GeminiCommandPlanner.parseActionPlanJson(json)
        assertEquals(1, plan.steps.size)
        assertEquals(AutomationStepType.AI_VOICE_CALL, plan.steps[0].stepType)
        assertEquals("Papa ji", plan.steps[0].targetHints.first())
        assertTrue(plan.steps[0].requiresConfirmation)
    }

    @Test
    fun `device security and call agent screens render controls and privacy disclosures`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val status = OmDeviceSecurityManager.readStatus(context)
        assertTrue(status.biometricCapabilitySummary.isNotBlank())

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_device_security_nav").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("device_lock_status_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_system_auth_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("device_security_list")
            .performScrollToNode(hasTestTag("auth_method_pattern"))
        composeTestRule.onNodeWithTag("auth_method_pattern").performClick()
        composeTestRule.onNodeWithTag("device_security_list")
            .performScrollToNode(hasTestTag("require_auth_sensitive_switch"))
        composeTestRule.onNodeWithTag("require_auth_sensitive_switch").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subscreen_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_call_agent_nav").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("call_disclosure_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("call_conversation_list")
            .performScrollToNode(hasTestTag("start_ai_call_button"))
        composeTestRule.onNodeWithTag("start_ai_call_button").assertIsDisplayed()
    }

    @Test
    fun `elevenlabs tts json scribe messages and encrypted vault behave securely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsJsonStr = com.example.voice.OmElevenLabsTtsClient.buildTtsRequestJson(
            text = "Namaste boss, main taiyar hoon.",
            config = com.example.voice.ElevenLabsTtsConfig(
                voiceId = "jjObdSBxCdXSCA8AtQ8j",
                languageCode = "hi",
                streamingEnabled = true,
                speed = 0.95f,
                stability = 0.65f,
                similarityBoost = 0.80f
            )
        )
        val ttsJson = org.json.JSONObject(ttsJsonStr)
        assertEquals("eleven_flash_v2_5", ttsJson.getString("model_id"))
        assertEquals("hi", ttsJson.getString("language_code"))
        val vs = ttsJson.getJSONObject("voice_settings")
        assertEquals(0.95, vs.getDouble("speed"), 0.01)
        assertEquals(0.65, vs.getDouble("stability"), 0.01)
        assertEquals(0.80, vs.getDouble("similarity_boost"), 0.01)

        val chunkJson = org.json.JSONObject(
            com.example.voice.OmElevenLabsSttClient.buildAudioChunkJson(byteArrayOf(1, 2, 3, 4), commit = true)
        )
        assertEquals("input_audio_chunk", chunkJson.getString("message_type"))
        assertEquals(true, chunkJson.getBoolean("commit"))
        assertEquals(16000, chunkJson.getInt("sample_rate"))
        assertTrue(chunkJson.getString("audio_base_64").isNotEmpty())

        val partial = com.example.voice.OmElevenLabsSttClient.parseScribeMessage(
            """{"message_type":"partial_transcript","text":"Papa ji ko","language_code":"hi"}"""
        )
        assertEquals("partial_transcript", partial?.type)
        assertEquals("Papa ji ko", partial?.text)

        val committed = com.example.voice.OmElevenLabsSttClient.parseScribeMessage(
            """{"message_type":"committed_transcript","text":"Papa ji ko phone karo","language_code":"hi"}"""
        )
        assertEquals("committed_transcript", committed?.type)
        assertEquals("Papa ji ko phone karo", committed?.text)

        val vault = ApiKeyVault(context)
        vault.clearElevenLabsApiKey()
        // Dummy placeholder check never exposes real secrets
        vault.saveElevenLabsApiKey("demo_eleven_key_0000000000000000")
        assertEquals("demo_eleven_key_0000000000000000", vault.getElevenLabsApiKey())
        vault.clearElevenLabsApiKey()
        assertFalse(vault.hasVaultStoredElevenLabsKey())
    }

    @Test
    fun `elevenlabs controls appear in voice studio and api manager`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_tab_voice_control").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("set_elevenlabs_main_voice_button"))
        composeTestRule.onNodeWithTag("set_elevenlabs_main_voice_button").performScrollTo()
        composeTestRule.onNodeWithTag("set_elevenlabs_main_voice_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_elevenlabs_voice_button").performScrollTo()
        composeTestRule.onNodeWithTag("test_elevenlabs_voice_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("elevenlabs_tts_switch"))
        composeTestRule.onNodeWithTag("elevenlabs_tts_switch").performScrollTo()
        composeTestRule.onNodeWithTag("elevenlabs_tts_switch").assertIsDisplayed()

        composeTestRule.onNodeWithTag("voice_control_list")
            .performScrollToNode(hasTestTag("elevenlabs_speed_slider"))
        composeTestRule.onNodeWithTag("elevenlabs_speed_slider").performScrollTo()
        composeTestRule.onNodeWithTag("elevenlabs_speed_slider").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_tab_ai_brain").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("ai_brain_list")
            .performScrollToNode(hasTestTag("open_api_manager_card"))
        composeTestRule.onNodeWithTag("open_api_manager_card").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("api_manager_list")
            .performScrollToNode(hasTestTag("elevenlabs_api_key_input"))
        composeTestRule.onNodeWithTag("elevenlabs_api_key_input").performScrollTo()
        composeTestRule.onNodeWithTag("elevenlabs_api_key_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("api_manager_list")
            .performScrollToNode(hasTestTag("elevenlabs_voice_id_input"))
        composeTestRule.onNodeWithTag("elevenlabs_voice_id_input").performScrollTo()
        composeTestRule.onNodeWithTag("elevenlabs_voice_id_input").assertIsDisplayed()
    }
}
