package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.example.security.OmAuthMethod
import com.example.voice.OmVoiceCatalog
import com.example.voice.ShakeSensitivity

private val Context.omDataStore: DataStore<Preferences> by preferencesDataStore(name = "om_settings")

enum class OmLanguageMode(
    val label: String,
    val shortBadge: String,
    val bcp47Tag: String,
    val promptDirective: String
) {
    AUTO(
        label = "Auto (Multi-Language)",
        shortBadge = "Auto",
        bcp47Tag = "en-IN",
        promptDirective = "Detect the user's language automatically (English, Hindi, Hinglish, Marathi, Bengali, Tamil, Telugu, Gujarati, Punjabi, Kannada, Malayalam, Urdu, etc.) and reply naturally in that exact same language and style."
    ),
    HINGLISH(
        label = "Hinglish (Desi Jarvis)",
        shortBadge = "Hinglish",
        bcp47Tag = "hi-IN",
        promptDirective = "Always reply in crisp, smart Hinglish (natural mix of Hindi and English written in Latin script, e.g. 'Ji boss, YouTube par Mr. Beast search kar raha hoon.')."
    ),
    ENGLISH(
        label = "English",
        shortBadge = "English",
        bcp47Tag = "en-IN",
        promptDirective = "Always reply in sharp, natural, polite Jarvis-style English, and set replyLanguage to en-IN."
    ),
    HINDI(
        label = "Hindi (हिन्दी)",
        shortBadge = "Hindi",
        bcp47Tag = "hi-IN",
        promptDirective = "Always reply in natural conversational Hindi using Devanagari script, and set replyLanguage to hi-IN."
    ),
    MARATHI(
        label = "Marathi (मराठी)",
        shortBadge = "Marathi",
        bcp47Tag = "mr-IN",
        promptDirective = "Always reply in natural conversational Marathi using Devanagari script, and set replyLanguage to mr-IN."
    ),
    BENGALI(
        label = "Bengali (বাংলা)",
        shortBadge = "Bengali",
        bcp47Tag = "bn-IN",
        promptDirective = "Always reply in natural conversational Bengali script, and set replyLanguage to bn-IN."
    ),
    TAMIL(
        label = "Tamil (தமிழ்)",
        shortBadge = "Tamil",
        bcp47Tag = "ta-IN",
        promptDirective = "Always reply in natural conversational Tamil script, and set replyLanguage to ta-IN."
    ),
    TELUGU(
        label = "Telugu (తెలుగు)",
        shortBadge = "Telugu",
        bcp47Tag = "te-IN",
        promptDirective = "Always reply in natural conversational Telugu script, and set replyLanguage to te-IN."
    ),
    GUJARATI(
        label = "Gujarati (ગુજરાતી)",
        shortBadge = "Gujarati",
        bcp47Tag = "gu-IN",
        promptDirective = "Always reply in natural conversational Gujarati script, and set replyLanguage to gu-IN."
    ),
    PUNJABI(
        label = "Punjabi (ਪੰਜਾਬੀ)",
        shortBadge = "Punjabi",
        bcp47Tag = "pa-IN",
        promptDirective = "Always reply in natural conversational Punjabi (Gurmukhi script), and set replyLanguage to pa-IN."
    ),
    KANNADA(
        label = "Kannada (ಕನ್ನಡ)",
        shortBadge = "Kannada",
        bcp47Tag = "kn-IN",
        promptDirective = "Always reply in natural conversational Kannada script, and set replyLanguage to kn-IN."
    ),
    MALAYALAM(
        label = "Malayalam (മലയാളം)",
        shortBadge = "Malayalam",
        bcp47Tag = "ml-IN",
        promptDirective = "Always reply in natural conversational Malayalam script, and set replyLanguage to ml-IN."
    ),
    URDU(
        label = "Urdu (اردو)",
        shortBadge = "Urdu",
        bcp47Tag = "ur-IN",
        promptDirective = "Always reply in natural conversational Urdu script, and set replyLanguage to ur-IN."
    );

    companion object {
        val supportedBcp47Tags: List<String> by lazy {
            entries.map { it.bcp47Tag }.distinct()
        }
    }
}

enum class WakeSensitivity(val label: String, val description: String) {
    HIGH("High (Sensitive)", "Triggers easily even on soft speech or partial matches"),
    BALANCED("Balanced (Recommended)", "Resistant to background TV/crowd noise while staying responsive"),
    STRICT("Strict (Noisy Rooms)", "Requires crisp 'Hey Om' pronunciation to prevent false wakes")
}

enum class AiProviderMode(val label: String, val description: String) {
    AUTO("Auto (Custom Key → Firebase AI)", "Uses your personal Gemini API key when saved, otherwise built-in Firebase AI Logic"),
    CUSTOM_KEY("Personal Gemini API Key", "Uses only the Gemini API key configured in API Manager"),
    FIREBASE_AI("Built-in Firebase AI Logic", "Uses App Check attested Firebase AI without a client key")
}

data class OmUserSettings(
    val userDisplayName: String = "OM",
    val wakeServiceEnabled: Boolean = false,
    val floatingOverlayEnabled: Boolean = true,
    val shakeEnabled: Boolean = false,
    val shakeSensitivity: ShakeSensitivity = ShakeSensitivity.MEDIUM,
    val languageMode: OmLanguageMode = OmLanguageMode.AUTO,
    val selectedVoiceId: String = OmVoiceCatalog.DEFAULT_VOICE_ID,
    val voicePitch: Float = 1.0f,
    val speechRate: Float = 1.0f,
    val noiseGateEnabled: Boolean = true,
    val preferredAuthMethod: OmAuthMethod = OmAuthMethod.BIOMETRIC,
    val requireAuthForSensitiveActions: Boolean = false,
    val callDisclosureAccepted: Boolean = false,
    val accessibilityDisclosureAccepted: Boolean = false,
    val conversationModeEnabled: Boolean = true,
    val bargeInEnabled: Boolean = true,
    val wakeSensitivity: WakeSensitivity = WakeSensitivity.BALANCED,
    val confirmSensitiveActions: Boolean = true,
    val autoRetryFailedSteps: Boolean = true,
    val speakStepProgress: Boolean = true,
    val lowRamPerformanceMode: Boolean = false,
    val aiProviderMode: AiProviderMode = AiProviderMode.AUTO,
    val customGeminiModel: String = "gemini-2.5-flash",
    val customSystemPersona: String = "",
    val elevenLabsEnabled: Boolean = true,
    val elevenLabsVoiceId: String = "jjObdSBxCdXSCA8AtQ8j",
    val elevenLabsLanguageCode: String = "hi",
    val elevenLabsStreamingEnabled: Boolean = true,
    val elevenLabsSpeed: Float = 0.95f,
    val elevenLabsStability: Float = 0.65f,
    val elevenLabsSimilarity: Float = 0.80f,
    val elevenLabsSttEnabled: Boolean = true,
    val elevenLabsSttModel: String = "scribe_v3_live"
)

class OmPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val WAKE_SERVICE_ENABLED = booleanPreferencesKey("wake_service_enabled")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val SHAKE_ENABLED = booleanPreferencesKey("shake_enabled")
        val SHAKE_SENSITIVITY = stringPreferencesKey("shake_sensitivity")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val SELECTED_VOICE_ID = stringPreferencesKey("selected_voice_id")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val NOISE_GATE_ENABLED = booleanPreferencesKey("noise_gate_enabled")
        val PREFERRED_AUTH_METHOD = stringPreferencesKey("preferred_auth_method")
        val REQUIRE_AUTH_SENSITIVE = booleanPreferencesKey("require_auth_sensitive")
        val CALL_DISCLOSURE_ACCEPTED = booleanPreferencesKey("call_disclosure_accepted")
        val ACCESSIBILITY_DISCLOSURE = booleanPreferencesKey("accessibility_disclosure_accepted")
        val CONVERSATION_MODE = booleanPreferencesKey("conversation_mode_enabled")
        val BARGE_IN = booleanPreferencesKey("barge_in_enabled")
        val WAKE_SENSITIVITY = stringPreferencesKey("wake_sensitivity")
        val CONFIRM_SENSITIVE = booleanPreferencesKey("confirm_sensitive_actions")
        val AUTO_RETRY = booleanPreferencesKey("auto_retry_failed_steps")
        val SPEAK_PROGRESS = booleanPreferencesKey("speak_step_progress")
        val LOW_RAM_MODE = booleanPreferencesKey("low_ram_performance_mode")
        val AI_PROVIDER_MODE = stringPreferencesKey("ai_provider_mode")
        val CUSTOM_MODEL = stringPreferencesKey("custom_gemini_model")
        val CUSTOM_PERSONA = stringPreferencesKey("custom_system_persona")
        val ELEVEN_ENABLED = booleanPreferencesKey("elevenlabs_enabled")
        val ELEVEN_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val ELEVEN_LANGUAGE = stringPreferencesKey("elevenlabs_language")
        val ELEVEN_STREAMING = booleanPreferencesKey("elevenlabs_streaming")
        val ELEVEN_SPEED = floatPreferencesKey("elevenlabs_speed")
        val ELEVEN_STABILITY = floatPreferencesKey("elevenlabs_stability")
        val ELEVEN_SIMILARITY = floatPreferencesKey("elevenlabs_similarity")
        val ELEVEN_STT_ENABLED = booleanPreferencesKey("elevenlabs_stt_enabled")
        val ELEVEN_STT_MODEL = stringPreferencesKey("elevenlabs_stt_model")
    }

    val settingsFlow: Flow<OmUserSettings> = context.omDataStore.data.map { prefs ->
        val modeName = prefs[Keys.LANGUAGE_MODE] ?: OmLanguageMode.AUTO.name
        val mode = OmLanguageMode.entries.firstOrNull { it.name == modeName } ?: OmLanguageMode.AUTO

        val sensName = prefs[Keys.WAKE_SENSITIVITY] ?: WakeSensitivity.BALANCED.name
        val sens = WakeSensitivity.entries.firstOrNull { it.name == sensName } ?: WakeSensitivity.BALANCED

        val shakeSensName = prefs[Keys.SHAKE_SENSITIVITY] ?: ShakeSensitivity.MEDIUM.name
        val shakeSens = ShakeSensitivity.entries.firstOrNull { it.name == shakeSensName } ?: ShakeSensitivity.MEDIUM

        val authMethodName = prefs[Keys.PREFERRED_AUTH_METHOD] ?: OmAuthMethod.BIOMETRIC.name
        val authMethod = OmAuthMethod.entries.firstOrNull { it.name == authMethodName } ?: OmAuthMethod.BIOMETRIC

        val providerName = prefs[Keys.AI_PROVIDER_MODE] ?: AiProviderMode.AUTO.name
        val provider = AiProviderMode.entries.firstOrNull { it.name == providerName } ?: AiProviderMode.AUTO

        OmUserSettings(
            userDisplayName = prefs[Keys.USER_DISPLAY_NAME]?.ifBlank { "OM" } ?: "OM",
            wakeServiceEnabled = prefs[Keys.WAKE_SERVICE_ENABLED] ?: false,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: true,
            shakeEnabled = prefs[Keys.SHAKE_ENABLED] ?: false,
            shakeSensitivity = shakeSens,
            languageMode = mode,
            selectedVoiceId = prefs[Keys.SELECTED_VOICE_ID]?.ifBlank { OmVoiceCatalog.DEFAULT_VOICE_ID }
                ?: OmVoiceCatalog.DEFAULT_VOICE_ID,
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.80f, 1.25f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.75f, 1.45f),
            noiseGateEnabled = prefs[Keys.NOISE_GATE_ENABLED] ?: true,
            preferredAuthMethod = authMethod,
            requireAuthForSensitiveActions = prefs[Keys.REQUIRE_AUTH_SENSITIVE] ?: false,
            callDisclosureAccepted = prefs[Keys.CALL_DISCLOSURE_ACCEPTED] ?: false,
            accessibilityDisclosureAccepted = prefs[Keys.ACCESSIBILITY_DISCLOSURE] ?: false,
            conversationModeEnabled = prefs[Keys.CONVERSATION_MODE] ?: true,
            bargeInEnabled = prefs[Keys.BARGE_IN] ?: true,
            wakeSensitivity = sens,
            confirmSensitiveActions = prefs[Keys.CONFIRM_SENSITIVE] ?: true,
            autoRetryFailedSteps = prefs[Keys.AUTO_RETRY] ?: true,
            speakStepProgress = prefs[Keys.SPEAK_PROGRESS] ?: true,
            lowRamPerformanceMode = prefs[Keys.LOW_RAM_MODE] ?: false,
            aiProviderMode = provider,
            customGeminiModel = prefs[Keys.CUSTOM_MODEL]?.ifBlank { "gemini-2.5-flash" } ?: "gemini-2.5-flash",
            customSystemPersona = prefs[Keys.CUSTOM_PERSONA] ?: "",
            elevenLabsEnabled = prefs[Keys.ELEVEN_ENABLED] ?: true,
            elevenLabsVoiceId = prefs[Keys.ELEVEN_VOICE_ID]?.ifBlank { "jjObdSBxCdXSCA8AtQ8j" } ?: "jjObdSBxCdXSCA8AtQ8j",
            elevenLabsLanguageCode = prefs[Keys.ELEVEN_LANGUAGE]?.ifBlank { "hi" } ?: "hi",
            elevenLabsStreamingEnabled = prefs[Keys.ELEVEN_STREAMING] ?: true,
            elevenLabsSpeed = (prefs[Keys.ELEVEN_SPEED] ?: 0.95f).coerceIn(0.70f, 1.20f),
            elevenLabsStability = (prefs[Keys.ELEVEN_STABILITY] ?: 0.65f).coerceIn(0.0f, 1.0f),
            elevenLabsSimilarity = (prefs[Keys.ELEVEN_SIMILARITY] ?: 0.80f).coerceIn(0.0f, 1.0f),
            elevenLabsSttEnabled = prefs[Keys.ELEVEN_STT_ENABLED] ?: true,
            elevenLabsSttModel = prefs[Keys.ELEVEN_STT_MODEL]?.ifBlank { "scribe_v3_live" } ?: "scribe_v3_live"
        )
    }

    suspend fun setWakeServiceEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.WAKE_SERVICE_ENABLED] = enabled }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    suspend fun setLanguageMode(mode: OmLanguageMode) {
        context.omDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setSelectedVoiceId(voiceId: String) {
        context.omDataStore.edit { it[Keys.SELECTED_VOICE_ID] = voiceId.ifBlank { OmVoiceCatalog.DEFAULT_VOICE_ID } }
    }

    suspend fun setVoicePitch(pitch: Float) {
        context.omDataStore.edit { it[Keys.VOICE_PITCH] = pitch.coerceIn(0.80f, 1.25f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.omDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.45f) }
    }

    suspend fun setNoiseGateEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.NOISE_GATE_ENABLED] = enabled }
    }

    suspend fun setAccessibilityDisclosureAccepted(accepted: Boolean) {
        context.omDataStore.edit { it[Keys.ACCESSIBILITY_DISCLOSURE] = accepted }
    }

    suspend fun setConversationModeEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.CONVERSATION_MODE] = enabled }
    }

    suspend fun setBargeInEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.BARGE_IN] = enabled }
    }

    suspend fun setWakeSensitivity(sensitivity: WakeSensitivity) {
        context.omDataStore.edit { it[Keys.WAKE_SENSITIVITY] = sensitivity.name }
    }

    suspend fun setConfirmSensitiveActions(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.CONFIRM_SENSITIVE] = enabled }
    }

    suspend fun setAutoRetryFailedSteps(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.AUTO_RETRY] = enabled }
    }

    suspend fun setSpeakStepProgress(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.SPEAK_PROGRESS] = enabled }
    }

    suspend fun setLowRamPerformanceMode(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.LOW_RAM_MODE] = enabled }
    }

    suspend fun setAiProviderMode(mode: AiProviderMode) {
        context.omDataStore.edit { it[Keys.AI_PROVIDER_MODE] = mode.name }
    }

    suspend fun setCustomGeminiModel(model: String) {
        context.omDataStore.edit { it[Keys.CUSTOM_MODEL] = model.trim().ifBlank { "gemini-2.5-flash" } }
    }

    suspend fun setCustomSystemPersona(persona: String) {
        context.omDataStore.edit { it[Keys.CUSTOM_PERSONA] = persona }
    }

    suspend fun setUserDisplayName(name: String) {
        context.omDataStore.edit { it[Keys.USER_DISPLAY_NAME] = name.trim().ifBlank { "OM" } }
    }

    suspend fun setShakeEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.SHAKE_ENABLED] = enabled }
    }

    suspend fun setShakeSensitivity(sensitivity: ShakeSensitivity) {
        context.omDataStore.edit { it[Keys.SHAKE_SENSITIVITY] = sensitivity.name }
    }

    suspend fun setPreferredAuthMethod(method: OmAuthMethod) {
        context.omDataStore.edit { it[Keys.PREFERRED_AUTH_METHOD] = method.name }
    }

    suspend fun setRequireAuthForSensitiveActions(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.REQUIRE_AUTH_SENSITIVE] = enabled }
    }

    suspend fun setCallDisclosureAccepted(accepted: Boolean) {
        context.omDataStore.edit { it[Keys.CALL_DISCLOSURE_ACCEPTED] = accepted }
    }

    suspend fun setElevenLabsEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.ELEVEN_ENABLED] = enabled }
    }

    suspend fun setElevenLabsVoiceId(voiceId: String) {
        val clean = voiceId.trim().ifBlank { OmVoiceCatalog.DEFAULT_ELEVENLABS_VOICE_ID }
        context.omDataStore.edit {
            it[Keys.ELEVEN_VOICE_ID] = clean
            it[Keys.ELEVEN_ENABLED] = true
            it[Keys.SELECTED_VOICE_ID] = "elevenlabs:$clean"
        }
    }

    suspend fun setElevenLabsAsMainVoice(voiceId: String = OmVoiceCatalog.DEFAULT_ELEVENLABS_VOICE_ID) {
        val clean = voiceId.trim().ifBlank { OmVoiceCatalog.DEFAULT_ELEVENLABS_VOICE_ID }
        context.omDataStore.edit {
            it[Keys.ELEVEN_ENABLED] = true
            it[Keys.ELEVEN_VOICE_ID] = clean
            it[Keys.SELECTED_VOICE_ID] = "elevenlabs:$clean"
        }
    }

    suspend fun setElevenLabsLanguageCode(code: String) {
        context.omDataStore.edit { it[Keys.ELEVEN_LANGUAGE] = code.trim().ifBlank { "hi" } }
    }

    suspend fun setElevenLabsStreamingEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.ELEVEN_STREAMING] = enabled }
    }

    suspend fun setElevenLabsSpeed(speed: Float) {
        context.omDataStore.edit { it[Keys.ELEVEN_SPEED] = speed.coerceIn(0.70f, 1.20f) }
    }

    suspend fun setElevenLabsStability(stability: Float) {
        context.vaultOrSelfEdit(Keys.ELEVEN_STABILITY, stability.coerceIn(0.0f, 1.0f))
    }

    suspend fun setElevenLabsSimilarity(similarity: Float) {
        context.omDataStore.edit { it[Keys.ELEVEN_SIMILARITY] = similarity.coerceIn(0.0f, 1.0f) }
    }

    suspend fun setElevenLabsSttEnabled(enabled: Boolean) {
        context.omDataStore.edit { it[Keys.ELEVEN_STT_ENABLED] = enabled }
    }

    suspend fun setElevenLabsSttModel(model: String) {
        context.omDataStore.edit { it[Keys.ELEVEN_STT_MODEL] = model.trim().ifBlank { "scribe_v3_live" } }
    }

    private suspend fun Context.vaultOrSelfEdit(key: Preferences.Key<Float>, value: Float) {
        omDataStore.edit { it[key] = value }
    }
}
