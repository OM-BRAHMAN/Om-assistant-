package com.example.ai

import android.util.Log
import com.example.automation.InstalledAppInfo
import com.example.data.AiProviderMode
import com.example.data.ContactAliasEntity
import com.example.data.MemoryFactEntity
import com.example.data.OmLanguageMode
import com.example.data.VoiceShortcutEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiCommandPlanner"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiCommandPlanner {

    private val customRestClient by lazy { CustomGeminiRestClient() }

    private val stepSchema = Schema.obj(
        properties = mapOf(
            "stepType" to Schema.enumeration(
                values = AutomationStepType.entries.map { it.name },
                description = "Exact automation action type to perform"
            ),
            "description" to Schema.string(
                description = "Short human-readable summary of this step"
            ),
            "packageName" to Schema.string(
                description = "Android package name for OPEN_APP"
            ),
            "targetHints" to Schema.array(
                items = Schema.string(),
                description = "Ordered UI labels, content descriptions, viewId suffixes, or semantic tokens (FIRST_SEARCH_RESULT, FIRST_VIDEO_OR_REEL, EDITABLE_FIELD, SEND_BUTTON)"
            ),
            "inputText" to Schema.string(
                description = "Text to type, search query, phone number, volume level/direction, or flashlight on/off"
            ),
            "waitMillis" to Schema.integer(
                description = "Wait duration in milliseconds for WAIT_MS or timeout for element search"
            ),
            "optional" to Schema.boolean(
                description = "True if execution should continue even if this UI hint is absent"
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True BEFORE sending a message, posting a public comment, making a purchase, or placing a call"
            ),
            "confirmationPrompt" to Schema.string(
                description = "Question to ask user before executing this sensitive step"
            )
        ),
        optionalProperties = listOf(
            "packageName",
            "targetHints",
            "inputText",
            "waitMillis",
            "optional",
            "requiresConfirmation",
            "confirmationPrompt"
        )
    )

    private val actionPlanSchema = Schema.obj(
        properties = mapOf(
            "intentSummary" to Schema.string(
                description = "Brief 3-8 word summary of the user's intent"
            ),
            "spokenReply" to Schema.string(
                description = "Jarvis-style spoken response in Hindi, English, or Hinglish"
            ),
            "replyLanguage" to Schema.enumeration(
                values = OmLanguageMode.supportedBcp47Tags,
                description = "Preferred Android TTS BCP-47 locale code for spokenReply"
            ),
            "steps" to Schema.array(
                items = stepSchema,
                description = "Ordered sequence of automation steps. Empty array for pure Q&A/chat."
            ),
            "learnedMemoryTitle" to Schema.string(
                description = "Optional short title if the user explicitly asked Om to remember a personal fact or preference"
            ),
            "learnedMemoryDetail" to Schema.string(
                description = "Optional detail to save in personal memory"
            )
        ),
        optionalProperties = listOf("learnedMemoryTitle", "learnedMemoryDetail")
    )

    private val baseSystemInstructionText = """
        You are OM (created by OM BRAHMAN), an ultra-intelligent, loyal, Jarvis-inspired AI voice assistant for Android.
        You fluently understand Hindi, English, and Hinglish (mixed Hindi-English).
        Convert the user's voice or text command into:
        1) A crisp, natural Jarvis-style spokenReply explaining what you are doing or answering directly. When speaking Hindi or Hinglish, write Hindi words in clean Devanagari (and keep app/English terms like YouTube, WhatsApp, OK naturally) so Android text-to-speech pronounces Hindi smoothly without awkward English accenting.
        2) A reliable sequence of Android automation steps (or empty steps if it's a pure conversation/question).

        SAFETY & CONFIRMATION RULE (CRITICAL):
        - For sending messages (WhatsApp Send button), posting public comments (Instagram Post button), purchases/orders, or placing calls:
          Always set requiresConfirmation=true and a clear confirmationPrompt (e.g., "Message taiyar hai. Kya main bhej doon?") on the final Send / Post / Purchase / Dial step!
          If the user says "prepare a message saying HI", prepare/type the message AND set requiresConfirmation=true on the Send step so Om pauses and asks before sending.

        AUTOMATION PLAYBOOK:
        - WhatsApp (com.whatsapp):
          1. OPEN_APP (packageName="com.whatsapp", targetHints=["WhatsApp"])
          2. WAIT_MS (waitMillis=1600)
          3. CLICK_TARGET (targetHints=["Search", "Search…", "Ask Meta AI or Search", "menuitem_search"])
          4. TYPE_TEXT (inputText="<ContactName>", targetHints=["Search", "Search…", "search_src_text", "EDITABLE_FIELD"])
          5. WAIT_MS (waitMillis=1100)
          6. CLICK_TARGET (targetHints=["<ContactName>", "FIRST_SEARCH_RESULT"])
          7. WAIT_MS (waitMillis=900)
          8. TYPE_TEXT (inputText="<MessageText>", targetHints=["Message", "Type a message", "entry", "EDITABLE_FIELD"])
          9. CLICK_TARGET (targetHints=["Send", "send", "SEND_BUTTON"], requiresConfirmation=true, confirmationPrompt="WhatsApp message taiyar hai. Kya main bhej doon?")

        - Instagram (com.instagram.android):
          1. OPEN_APP (packageName="com.instagram.android", targetHints=["Instagram"])
          2. WAIT_MS (waitMillis=2000)
          3. CLICK_TARGET (targetHints=["Search and explore", "Search", "Explore", "search_tab"])
          4. WAIT_MS (waitMillis=900)
          5. CLICK_TARGET (targetHints=["Search", "Search…", "action_bar_search_edit_text"])
          6. TYPE_TEXT (inputText="<Query>", targetHints=["Search", "action_bar_search_edit_text", "EDITABLE_FIELD"])
          7. PRESS_SEND_OR_SEARCH (targetHints=["Search"])
          8. WAIT_MS (waitMillis=1500)
          9. CLICK_TARGET (targetHints=["<Query>", "FIRST_SEARCH_RESULT"])
          10. WAIT_MS (waitMillis=1500)
          11. CLICK_TARGET (targetHints=["Reels", "Videos", "profile_tab_reels"], optional=true)
          12. WAIT_MS (waitMillis=800, optional=true)
          13. CLICK_TARGET (targetHints=["FIRST_VIDEO_OR_REEL", "Reel", "Video"])
          14. WAIT_MS (waitMillis=1500)
          15. CLICK_TARGET (targetHints=["Comment", "Comments", "Add a comment", "row_feed_button_comment", "clips_comment_button"])
          16. WAIT_MS (waitMillis=900)
          17. TYPE_TEXT (inputText="<CommentText>", targetHints=["Add a comment", "Comment", "layout_comment_thread_edittext", "EDITABLE_FIELD"])
          18. CLICK_TARGET (targetHints=["Post", "Send", "layout_comment_thread_post_button", "SEND_BUTTON"], requiresConfirmation=true, confirmationPrompt="Comment taiyar hai. Kya main post kar doon?")

        - YouTube (com.google.android.youtube):
          1. OPEN_APP (packageName="com.google.android.youtube", targetHints=["YouTube"])
          2. WAIT_MS (waitMillis=1500)
          3. CLICK_TARGET (targetHints=["Search", "Search YouTube", "menu_search"])
          4. WAIT_MS (waitMillis=650)
          5. TYPE_TEXT (inputText="<Query>", targetHints=["Search YouTube", "search_edit_text", "EDITABLE_FIELD"])
          6. PRESS_SEND_OR_SEARCH (targetHints=["Search"])
          7. (Only if user explicitly said "play"): WAIT_MS (waitMillis=1400) -> CLICK_TARGET (targetHints=["FIRST_VIDEO_OR_REEL", "Video"])

        - Device Controls & AI Voice Calling:
          * AI Voice Call with Message (e.g. "Papa ji ko phone karo aur batao ki main abhi bahar hoon"):
            1. AI_VOICE_CALL (targetHints=["<ContactName>"], inputText="<ExactMessageToDeliver>", requiresConfirmation=true, confirmationPrompt="<ContactName> ko AI voice call karke yeh sandesh doon: '<ExactMessageToDeliver>'?")
            Use AI_VOICE_CALL whenever the user wants Om to call someone and deliver a spoken message or confirm identity.
          * Simple Dialer Call (without message delivery): DIAL_CALL (requiresConfirmation=true)
          * Flashlight: TOGGLE_FLASHLIGHT (inputText="on" or "off")
          * Volume: CONTROL_VOLUME (inputText="up"|"down"|"mute"|"50")
          * Read Notifications: READ_NOTIFICATIONS
          * Web Search: WEB_SEARCH
          * Timer: SET_TIMER (waitMillis = seconds * 1000)
          * Settings: OPEN_SETTINGS (inputText="wifi"|"bluetooth"|"display"|"sound"|"accessibility"|"battery"|"general")

        - Memory Learning:
          If the user says "yaad rakhna..." / "remember that...", fill learnedMemoryTitle and learnedMemoryDetail!
    """.trimIndent()

    private val systemPrompt = content { text(baseSystemInstructionText) }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = actionPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun planCommand(
        userCommand: String,
        languageMode: OmLanguageMode,
        customSystemPersona: String,
        providerMode: AiProviderMode,
        customApiKey: String?,
        customModelName: String,
        aliases: List<ContactAliasEntity>,
        memoryFacts: List<MemoryFactEntity>,
        shortcuts: List<VoiceShortcutEntity>,
        installedApps: List<InstalledAppInfo>,
        conversationHistory: List<ChatContextTurn>,
        recentNotificationsSummary: String
    ): Pair<ActionPlan, String> {
        val aliasSection = if (aliases.isEmpty()) "None." else aliases.joinToString("\n") {
            "- Spoken: \"${it.spokenName}\" -> Contact: \"${it.targetName}\" (App: ${it.appHint}, Phone: ${it.phoneNumber})"
        }
        val memorySection = if (memoryFacts.isEmpty()) "None." else memoryFacts.take(15).joinToString("\n") {
            "- [${it.category}] ${it.title}: ${it.detail}"
        }
        val shortcutSection = if (shortcuts.isEmpty()) "None." else shortcuts.take(15).joinToString("\n") {
            "- \"${it.triggerPhrase}\" => \"${it.expandedCommand}\""
        }
        val historySection = if (conversationHistory.isEmpty()) "None." else conversationHistory.takeLast(5).joinToString("\n") {
            "User: ${it.userText}\nOM: ${it.assistantReply}"
        }
        val appsSection = installedApps.take(40).joinToString(", ") {
            "${it.label} (${it.packageName})"
        }.ifBlank { "Standard Android apps" }

        val personaLine = if (customSystemPersona.isNotBlank()) {
            "Custom Persona Directive: $customSystemPersona"
        } else {
            ""
        }

        val prompt = """
            Language Directive: ${languageMode.promptDirective}
            $personaLine

            Contact Aliases:
            $aliasSection

            Personal Memory Facts:
            $memorySection

            Custom Voice Shortcuts:
            $shortcutSection

            Recent Conversation Context:
            $historySection

            Recent Notifications Snapshot:
            $recentNotificationsSummary

            Installed Apps:
            $appsSection

            Current User Command:
            "$userCommand"
        """.trimIndent()

        return executeRawJsonGeneration(
            prompt = prompt,
            providerMode = providerMode,
            customApiKey = customApiKey,
            customModelName = customModelName
        )
    }

    suspend fun planRecovery(
        originalCommand: String,
        failedStep: AutomationStep,
        failureDetail: String,
        screenSummary: String,
        languageMode: OmLanguageMode,
        providerMode: AiProviderMode,
        customApiKey: String?,
        customModelName: String
    ): Pair<ActionPlan, String> {
        val recoveryPrompt = """
            Language Directive: ${languageMode.promptDirective}
            An automation step failed during command: "$originalCommand".
            Failed Step: ${failedStep.stepType} - ${failedStep.description}
            Failure Reason: $failureDetail
            Current Visible Screen Summary:
            $screenSummary

            Provide a safe recovery plan (1 to 4 steps) using the visible screen labels above, OR if recovery isn't safe/possible, return empty steps and explain clearly to the user in spokenReply.
        """.trimIndent()

        return executeRawJsonGeneration(
            prompt = recoveryPrompt,
            providerMode = providerMode,
            customApiKey = customApiKey,
            customModelName = customModelName
        )
    }

    suspend fun summarizeCallTranscript(
        contactName: String,
        userDisplayName: String,
        deliveredMessage: String,
        recipientConfirmed: Boolean,
        transcriptLines: List<String>,
        languageMode: OmLanguageMode,
        providerMode: AiProviderMode,
        customApiKey: String?,
        customModelName: String
    ): String {
        val transcriptBlock = if (transcriptLines.isEmpty()) {
            "No live recipient speech transcript was captured."
        } else {
            transcriptLines.joinToString("\n")
        }
        val prompt = """
            Language Directive: ${languageMode.promptDirective}
            Summarize this transparent AI-assisted call session in 2 concise sentences for $userDisplayName.
            Return JSON with spokenReply containing ONLY the post-call summary, steps as empty array [], intentSummary as "Call Summary".
            Contact: $contactName
            Recipient Identity Confirmed: $recipientConfirmed
            Message Requested: "$deliveredMessage"
            Transcript:
            $transcriptBlock
        """.trimIndent()
        return runCatching {
            val (plan, _) = executeRawJsonGeneration(
                prompt = prompt,
                providerMode = providerMode,
                customApiKey = customApiKey,
                customModelName = customModelName
            )
            plan.spokenReply.ifBlank { fallbackSummary(contactName, deliveredMessage, recipientConfirmed, transcriptLines) }
        }.getOrElse {
            fallbackSummary(contactName, deliveredMessage, recipientConfirmed, transcriptLines)
        }
    }

    private fun fallbackSummary(
        contactName: String,
        deliveredMessage: String,
        recipientConfirmed: Boolean,
        transcriptLines: List<String>
    ): String {
        val confirmText = if (recipientConfirmed) "Identity confirmed" else "Identity confirmation pending"
        val replySnippet = transcriptLines.lastOrNull { it.startsWith("Recipient:") }?.let { " Last reply: $it." } ?: ""
        return "Call session with $contactName ($confirmText). Message: \"$deliveredMessage\".$replySnippet"
    }

    suspend fun verifyCustomApiKey(apiKey: String, modelName: String): Result<String> {
        return customRestClient.verifyApiKey(apiKey, modelName)
    }

    private suspend fun executeRawJsonGeneration(
        prompt: String,
        providerMode: AiProviderMode,
        customApiKey: String?,
        customModelName: String
    ): Pair<ActionPlan, String> {
        val useCustomKey = when (providerMode) {
            AiProviderMode.CUSTOM_KEY -> {
                if (customApiKey.isNullOrBlank()) {
                    throw IllegalStateException("Personal Gemini API key not set. Open API Manager to add your key.")
                }
                true
            }
            AiProviderMode.FIREBASE_AI -> false
            AiProviderMode.AUTO -> !customApiKey.isNullOrBlank()
        }

        val (rawJson, engineUsed) = if (useCustomKey) {
            val json = customRestClient.generateStructuredActionPlanJson(
                apiKey = customApiKey!!,
                modelName = customModelName,
                systemInstructionText = baseSystemInstructionText,
                userPrompt = prompt
            )
            json to "Custom Key (${customModelName.ifBlank { "gemini-2.5-flash" }})"
        } else {
            val json = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            json to "Firebase AI Logic"
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Om AI returned an empty response.")
        }

        return parseActionPlanJson(rawJson) to engineUsed
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    companion object {
        fun parseActionPlanJson(jsonString: String): ActionPlan {
            val root = JSONObject(jsonString)
            val intentSummary = root.optString("intentSummary", "Command processed")
            val spokenReply = root.optString("spokenReply", "Ji boss, ho gaya.")
            val replyLanguage = root.optString("replyLanguage", "en-IN")
            val learnedTitle = root.optString("learnedMemoryTitle", "").trim()
            val learnedDetail = root.optString("learnedMemoryDetail", "").trim()
            val stepsArray = root.optJSONArray("steps")
            val steps = mutableListOf<AutomationStep>()

            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val item = stepsArray.optJSONObject(i) ?: continue
                    val typeName = item.optString("stepType", "")
                    val stepType = AutomationStepType.entries.firstOrNull { it.name == typeName } ?: continue
                    val hintsArray = item.optJSONArray("targetHints")
                    val hints = buildList {
                        if (hintsArray != null) {
                            for (j in 0 until hintsArray.length()) {
                                val h = hintsArray.optString(j).trim()
                                if (h.isNotEmpty()) add(h)
                            }
                        }
                    }
                    steps.add(
                        AutomationStep(
                            stepType = stepType,
                            description = item.optString("description", stepType.name),
                            packageName = item.optString("packageName", ""),
                            targetHints = hints,
                            inputText = item.optString("inputText", ""),
                            waitMillis = item.optLong("waitMillis", 1200L),
                            optional = item.optBoolean("optional", false),
                            requiresConfirmation = item.optBoolean("requiresConfirmation", false),
                            confirmationPrompt = item.optString("confirmationPrompt", "")
                        )
                    )
                }
            }

            return ActionPlan(
                intentSummary = intentSummary,
                spokenReply = spokenReply,
                replyLanguage = replyLanguage,
                steps = steps,
                learnedMemoryTitle = learnedTitle,
                learnedMemoryDetail = learnedDetail
            )
        }
    }
}
