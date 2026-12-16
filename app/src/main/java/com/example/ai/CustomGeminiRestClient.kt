package com.example.ai

import com.example.data.OmLanguageMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class CustomGeminiRestClient {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateStructuredActionPlanJson(
        apiKey: String,
        modelName: String,
        systemInstructionText: String,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val cleanModel = modelName.trim().ifBlank { "gemini-2.5-flash" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=${apiKey.trim()}"

        val bodyJson = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstructionText))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("responseSchema", buildRestResponseSchema())
                    put("maxOutputTokens", 4096)
                    put("temperature", 0.3)
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message")
                }.getOrNull()
                throw IllegalStateException(
                    errMsg?.takeIf { it.isNotBlank() }
                        ?: "Gemini API error HTTP ${response.code}"
                )
            }
            val parsed = JSONObject(raw)
            val candidates = parsed.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini API returned no candidates.")
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("Gemini API returned empty candidate.")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("Gemini API returned no content parts.")
            val text = StringBuilder()
            for (i in 0 until parts.length()) {
                val chunk = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (chunk.isNotEmpty()) text.append(chunk)
            }
            text.toString()
        }
    }

    suspend fun verifyApiKey(apiKey: String, modelName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "API key cannot be empty." }
            val cleanModel = modelName.trim().ifBlank { "gemini-2.5-flash" }
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel?key=$cleanKey"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message")
                    }.getOrNull()
                    throw IllegalStateException(errMsg ?: "HTTP ${response.code}: Key verification failed")
                }
                val displayName = JSONObject(raw).optString("displayName", cleanModel)
                "Verified ($displayName)"
            }
        }
    }

    private fun buildRestResponseSchema(): JSONObject {
        val stepProperties = JSONObject().apply {
            put(
                "stepType",
                JSONObject().apply {
                    put("type", "STRING")
                    put("enum", JSONArray(AutomationStepType.entries.map { it.name }))
                }
            )
            put("description", JSONObject().put("type", "STRING"))
            put("packageName", JSONObject().put("type", "STRING"))
            put(
                "targetHints",
                JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().put("type", "STRING"))
                }
            )
            put("inputText", JSONObject().put("type", "STRING"))
            put("waitMillis", JSONObject().put("type", "INTEGER"))
            put("optional", JSONObject().put("type", "BOOLEAN"))
            put("requiresConfirmation", JSONObject().put("type", "BOOLEAN"))
            put("confirmationPrompt", JSONObject().put("type", "STRING"))
        }

        val stepSchema = JSONObject().apply {
            put("type", "OBJECT")
            put("properties", stepProperties)
            put("required", JSONArray(listOf("stepType", "description")))
        }

        val rootProperties = JSONObject().apply {
            put("intentSummary", JSONObject().put("type", "STRING"))
            put("spokenReply", JSONObject().put("type", "STRING"))
            put(
                "replyLanguage",
                JSONObject().apply {
                    put("type", "STRING")
                    put("enum", JSONArray(OmLanguageMode.supportedBcp47Tags))
                }
            )
            put(
                "steps",
                JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", stepSchema)
                }
            )
            put("learnedMemoryTitle", JSONObject().put("type", "STRING"))
            put("learnedMemoryDetail", JSONObject().put("type", "STRING"))
        }

        return JSONObject().apply {
            put("type", "OBJECT")
            put("properties", rootProperties)
            put("required", JSONArray(listOf("intentSummary", "spokenReply", "replyLanguage", "steps")))
        }
    }
}
