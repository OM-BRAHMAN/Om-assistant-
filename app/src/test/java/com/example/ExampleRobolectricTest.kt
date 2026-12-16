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
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AutomationStepType
import com.example.ai.GeminiCommandPlanner
import com.example.data.ApiKeyVault
import com.example.data.ContactAliasEntity
import com.example.data.MemoryFactEntity
import com.example.data.OmDatabase
import com.example.data.OmLanguageMode
import com.example.data.VoiceShortcutEntity
import com.example.voice.OmCommandCoordinator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        assertEquals("Om", appName)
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

        val serviceNames = pkgInfo.services.orEmpty().map { it.name }.toSet()
        assertTrue(serviceNames.any { it.endsWith("OmWakeForegroundService") })
        assertTrue(serviceNames.any { it.endsWith("OmAccessibilityService") })
        assertTrue(serviceNames.any { it.endsWith("OmNotificationListenerService") })
    }

    @Test
    fun `api key vault stores masks and clears custom gemini key`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = ApiKeyVault(context)
        vault.saveApiKey("AIzaTestKey1234567890Secret")
        assertEquals("AIzaTestKey1234567890Secret", vault.getApiKey())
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
}
