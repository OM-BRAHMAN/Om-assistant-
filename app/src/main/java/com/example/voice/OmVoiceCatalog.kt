package com.example.voice

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

enum class OmVoiceCategory(val label: String) {
    ALL("All"),
    INDIAN_MALE("Indian Male"),
    INDIAN_FEMALE("Indian Female"),
    MALE("Male"),
    FEMALE("Female")
}

data class OmVoiceOption(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val category: OmVoiceCategory,
    val preferredLocaleTag: String,
    val defaultPitch: Float,
    val defaultRate: Float,
    val targetGenderHint: String,
    val preferIndian: Boolean,
    val deviceVoiceName: String? = null,
    val isNetworkVoice: Boolean = false,
    val isPreset: Boolean = true
)

object OmVoiceCatalog {

    const val DEFAULT_ELEVENLABS_VOICE_ID = "jjObdSBxCdXSCA8AtQ8j"
    const val DEFAULT_VOICE_ID = "elevenlabs:$DEFAULT_ELEVENLABS_VOICE_ID"

    val curatedPresets: List<OmVoiceOption> = listOf(
        // ElevenLabs Custom Studio Voice (Default Main Voice)
        elevenLabsVoiceOption(DEFAULT_ELEVENLABS_VOICE_ID),
        // Indian Male
        OmVoiceOption(
            id = "preset:aarav_in_male",
            displayName = "Aarav (Indian Male)",
            subtitle = "Natural warm Hindi & English • Balanced Jarvis tone",
            category = OmVoiceCategory.INDIAN_MALE,
            preferredLocaleTag = "hi-IN",
            defaultPitch = 0.96f,
            defaultRate = 1.00f,
            targetGenderHint = "male",
            preferIndian = true
        ),
        OmVoiceOption(
            id = "preset:kabir_in_male",
            displayName = "Kabir (Deep Indian Male)",
            subtitle = "Calm authoritative Hindi & English • Deeper resonance",
            category = OmVoiceCategory.INDIAN_MALE,
            preferredLocaleTag = "hi-IN",
            defaultPitch = 0.86f,
            defaultRate = 0.96f,
            targetGenderHint = "male",
            preferIndian = true
        ),
        OmVoiceOption(
            id = "preset:rohan_in_male",
            displayName = "Rohan (Friendly Indian Male)",
            subtitle = "Conversational everyday Hindi & English • Crisp cadence",
            category = OmVoiceCategory.INDIAN_MALE,
            preferredLocaleTag = "en-IN",
            defaultPitch = 1.02f,
            defaultRate = 1.03f,
            targetGenderHint = "male",
            preferIndian = true
        ),
        // Indian Female
        OmVoiceOption(
            id = "preset:ananya_in_female",
            displayName = "Ananya (Indian Female)",
            subtitle = "Warm natural Hindi & English • Clear pronunciation",
            category = OmVoiceCategory.INDIAN_FEMALE,
            preferredLocaleTag = "hi-IN",
            defaultPitch = 1.04f,
            defaultRate = 1.00f,
            targetGenderHint = "female",
            preferIndian = true
        ),
        OmVoiceOption(
            id = "preset:meera_in_female",
            displayName = "Meera (Soft Indian Female)",
            subtitle = "Gentle, calm Hindi & English • Relaxed delivery",
            category = OmVoiceCategory.INDIAN_FEMALE,
            preferredLocaleTag = "hi-IN",
            defaultPitch = 0.98f,
            defaultRate = 0.95f,
            targetGenderHint = "female",
            preferIndian = true
        ),
        OmVoiceOption(
            id = "preset:diya_in_female",
            displayName = "Diya (Expressive Indian Female)",
            subtitle = "Bright conversational Hindi & Indian English",
            category = OmVoiceCategory.INDIAN_FEMALE,
            preferredLocaleTag = "en-IN",
            defaultPitch = 1.10f,
            defaultRate = 1.04f,
            targetGenderHint = "female",
            preferIndian = true
        ),
        // Global / English-Compatible Male
        OmVoiceOption(
            id = "preset:jarvis_male",
            displayName = "Jarvis (Studio Male)",
            subtitle = "Composed AI assistant voice for English & Hindi",
            category = OmVoiceCategory.MALE,
            preferredLocaleTag = "en-IN",
            defaultPitch = 0.90f,
            defaultRate = 1.00f,
            targetGenderHint = "male",
            preferIndian = false
        ),
        OmVoiceOption(
            id = "preset:ryan_male",
            displayName = "Ryan (Natural Male)",
            subtitle = "Smooth everyday conversational male voice",
            category = OmVoiceCategory.MALE,
            preferredLocaleTag = "en-US",
            defaultPitch = 0.96f,
            defaultRate = 1.00f,
            targetGenderHint = "male",
            preferIndian = false
        ),
        OmVoiceOption(
            id = "preset:arthur_male",
            displayName = "Arthur (Classic Male)",
            subtitle = "Polished calm British-style male timbre",
            category = OmVoiceCategory.MALE,
            preferredLocaleTag = "en-GB",
            defaultPitch = 0.92f,
            defaultRate = 0.97f,
            targetGenderHint = "male",
            preferIndian = false
        ),
        // Global / English-Compatible Female
        OmVoiceOption(
            id = "preset:aria_female",
            displayName = "Aria (Natural Female)",
            subtitle = "Smooth expressive natural female assistant",
            category = OmVoiceCategory.FEMALE,
            preferredLocaleTag = "en-US",
            defaultPitch = 1.05f,
            defaultRate = 1.00f,
            targetGenderHint = "female",
            preferIndian = false
        ),
        OmVoiceOption(
            id = "preset:nova_female",
            displayName = "Nova (Crisp Female)",
            subtitle = "High-clarity female voice for commands & replies",
            category = OmVoiceCategory.FEMALE,
            preferredLocaleTag = "en-IN",
            defaultPitch = 1.09f,
            defaultRate = 1.03f,
            targetGenderHint = "female",
            preferIndian = false
        ),
        OmVoiceOption(
            id = "preset:claire_female",
            displayName = "Claire (Calm Female)",
            subtitle = "Warm gentle conversational female tone",
            category = OmVoiceCategory.FEMALE,
            preferredLocaleTag = "en-GB",
            defaultPitch = 1.01f,
            defaultRate = 0.96f,
            targetGenderHint = "female",
            preferIndian = false
        )
    )

    private val knownFemaleVoiceTokens = setOf(
        "female", "woman", "hia", "hic", "hie", "ena", "enb", "enc",
        "sfb", "tpf", "iol", "iom", "iom", "f0", "wavenet-a", "wavenet-d",
        "neural2-a", "neural2-d", "cfn", "ekd", "lekha", "neerja", "swara"
    )

    private val knownMaleVoiceTokens = setOf(
        "male", "man", "hib", "hid", "hif", "end", "ene", "eng",
        "sfa", "tpm", "cfd", "wavenet-b", "wavenet-c", "neural2-b",
        "neural2-c", "prabhat", "madhur", "rishi"
    )

    fun buildCombinedCatalog(engine: TextToSpeech?): List<OmVoiceOption> {
        val deviceVoices = discoverCompatibleDeviceVoices(engine)
        return curatedPresets + deviceVoices
    }

    fun discoverCompatibleDeviceVoices(engine: TextToSpeech?): List<OmVoiceOption> {
        val rawVoices = runCatching { engine?.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (rawVoices.isEmpty()) return emptyList()

        return rawVoices
            .filter { voice ->
                val lang = voice.locale?.language?.lowercase(Locale.ROOT).orEmpty()
                lang == "hi" || lang == "en"
            }
            .sortedWith(
                compareBy<Voice>(
                    { if (it.locale?.language.equals("hi", true) || it.locale?.country.equals("IN", true)) 0 else 1 },
                    { if (it.isNetworkConnectionRequired) 1 else 0 },
                    { -it.quality },
                    { it.name }
                )
            )
            .take(36)
            .mapIndexed { idx, voice ->
                val locale = voice.locale ?: Locale.forLanguageTag("en-IN")
                val tag = locale.toLanguageTag().ifBlank { "en-IN" }
                val isIndian = locale.language.equals("hi", ignoreCase = true) ||
                    locale.country.equals("IN", ignoreCase = true)
                val inferredGender = inferGender(voice)
                val category = when {
                    isIndian && inferredGender == "female" -> OmVoiceCategory.INDIAN_FEMALE
                    isIndian -> OmVoiceCategory.INDIAN_MALE
                    inferredGender == "female" -> OmVoiceCategory.FEMALE
                    else -> OmVoiceCategory.MALE
                }
                val regionLabel = when {
                    locale.language.equals("hi", ignoreCase = true) -> "Hindi (HI+EN)"
                    locale.country.equals("IN", ignoreCase = true) -> "Indian English (EN-IN)"
                    locale.country.equals("GB", ignoreCase = true) -> "British English"
                    else -> "English (${locale.country.ifBlank { "US" }})"
                }
                val qualityBadge = if (voice.isNetworkConnectionRequired) "HD Network" else "Offline Ready"
                val shortCode = voice.name
                    .substringAfter("-x-", voice.name)
                    .removeSuffix("-local")
                    .removeSuffix("-network")
                    .uppercase(Locale.ROOT)
                    .take(10)

                OmVoiceOption(
                    id = "device:${voice.name}",
                    displayName = "Device Voice ${idx + 1} ($shortCode)",
                    subtitle = "$regionLabel • ${category.label} • $qualityBadge",
                    category = category,
                    preferredLocaleTag = tag,
                    defaultPitch = 1.0f,
                    defaultRate = 1.0f,
                    targetGenderHint = inferredGender,
                    preferIndian = isIndian,
                    deviceVoiceName = voice.name,
                    isNetworkVoice = voice.isNetworkConnectionRequired,
                    isPreset = false
                )
            }
    }

    fun elevenLabsVoiceOption(voiceId: String): OmVoiceOption {
        val clean = voiceId.trim().ifBlank { DEFAULT_ELEVENLABS_VOICE_ID }
        return OmVoiceOption(
            id = "elevenlabs:$clean",
            displayName = if (clean == DEFAULT_ELEVENLABS_VOICE_ID) {
                "OM Studio Hindi (ElevenLabs Main)"
            } else {
                "ElevenLabs Studio ($clean)"
            },
            subtitle = "Streaming Hindi & Hinglish • Voice ID $clean • Auto-fallback",
            category = OmVoiceCategory.INDIAN_MALE,
            preferredLocaleTag = "hi-IN",
            defaultPitch = 1.0f,
            defaultRate = 0.95f,
            targetGenderHint = "male",
            preferIndian = true,
            deviceVoiceName = clean,
            isNetworkVoice = true
        )
    }

    fun findOption(selectedVoiceId: String, catalog: List<OmVoiceOption>): OmVoiceOption {
        if (selectedVoiceId.startsWith("elevenlabs:")) {
            val customId = selectedVoiceId.removePrefix("elevenlabs:").ifBlank { DEFAULT_ELEVENLABS_VOICE_ID }
            return catalog.firstOrNull { it.id == selectedVoiceId } ?: elevenLabsVoiceOption(customId)
        }
        return catalog.firstOrNull { it.id == selectedVoiceId }
            ?: curatedPresets.firstOrNull { it.id == selectedVoiceId }
            ?: curatedPresets.first()
    }

    fun resolveAndroidVoice(engine: TextToSpeech, option: OmVoiceOption): Voice? {
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return null

        if (!option.deviceVoiceName.isNullOrBlank()) {
            voices.firstOrNull { it.name == option.deviceVoiceName }?.let { return it }
        }

        val compatible = voices.filter { voice ->
            val lang = voice.locale?.language?.lowercase(Locale.ROOT).orEmpty()
            lang == "hi" || lang == "en"
        }
        if (compatible.isEmpty()) return null

        return compatible.maxByOrNull { voice ->
            var score = 0
            val loc = voice.locale
            val lang = loc?.language?.lowercase(Locale.ROOT).orEmpty()
            val country = loc?.country?.uppercase(Locale.ROOT).orEmpty()
            val tag = loc?.toLanguageTag().orEmpty()

            if (tag.equals(option.preferredLocaleTag, ignoreCase = true)) score += 60
            if (option.preferIndian) {
                if (lang == "hi") score += 45 else if (country == "IN") score += 35
            } else {
                if (lang == "en" && country == "IN") score += 20
                if (lang == "en") score += 15
            }

            val gender = inferGender(voice)
            if (gender == option.targetGenderHint) score += 30

            if (!voice.isNetworkConnectionRequired) score += 15
            score += (voice.quality / 100)
            score
        }
    }

    private fun inferGender(voice: Voice): String {
        val raw = (voice.name + " " + voice.features.orEmpty().joinToString(" "))
            .lowercase(Locale.ROOT)
        if (knownFemaleVoiceTokens.any { raw.contains(it) }) return "female"
        if (knownMaleVoiceTokens.any { raw.contains(it) }) return "male"
        return if (voice.name.hashCode() and 1 == 0) "female" else "male"
    }
}

object OmHindiSpeechNormalizer {

    private val exactReplacements = linkedMapOf(
        "batayo" to "बताओ",
        "batao" to "बताओ",
        "sun raha hoon... boliye" to "सुन रहा हूँ... बोलिए",
        "sun raha hoon" to "सुन रहा हूँ",
        "soch raha hoon..." to "सोच रहा हूँ...",
        "soch raha hoon" to "सोच रहा हूँ",
        "theek hai boss" to "ठीक है बॉस",
        "done boss" to "डन बॉस",
        "complete ho gaya" to "कम्पलीट हो गया",
        "maine send cancel kar diya hai" to "मैंने सेंड कैंसिल कर दिया है",
        "kar raha hoon" to "कर रहा हूँ",
        "khol raha hoon" to "खोल रहा हूँ",
        "khol kar" to "खोल कर",
        "taiyar hai" to "तैयार है",
        "kya main bhej doon" to "क्या मैं भेज दूँ",
        "kya main post kar doon" to "क्या मैं पोस्ट कर दूँ",
        "bhej doon" to "भेज दूँ",
        "samajh nahi aaya" to "समझ नहीं आया",
        "dubara bolein" to "दोबारा बोलें",
        "ke liye" to "के लिए",
        "mere notifications" to "मेरे नोटिफिकेशन्स",
        "padho" to "पढ़ो"
    )

    fun normalizeForSpeech(text: String, allowHindiNormalization: Boolean): String {
        var cleaned = text
            .replace("**", "")
            .replace("•", ", ")
            .replace("=>", " ")
            .replace("...", ", ")
            .trim()

        if (!allowHindiNormalization || cleaned.isEmpty()) return cleaned

        for ((latin, devanagari) in exactReplacements) {
            cleaned = cleaned.replace(
                Regex("\\b${Regex.escape(latin)}\\b", RegexOption.IGNORE_CASE),
                devanagari
            )
        }
        return cleaned
    }
}
