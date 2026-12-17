package com.example.voice

import com.example.data.WakeSensitivity
import java.util.Locale

object WakePhraseMatcher {

    private val strictWakeRegex = Regex(
        "\\b(?:hey|hay)\\s+(?:om|ohm|aum)\\b|हे\\s*ओम"
    )

    private val balancedWakeRegex = Regex(
        "\\b(?:hey|he|hay|ok|okay|oye|suno)\\s+(?:om|ohm|aum)\\b|हे\\s*ओम|हय\\s*ओम|ओके\\s*ओम"
    )

    private val highWakeRegex = Regex(
        "\\b(?:hey|he|hay|hi|ok|okay|hello|oye|sun|suno)\\s*(?:om|ohm|aum|home)\\b|\\bheyom\\b|हे\\s*ओम|ओम"
    )

    private val emergencyStopRegex = Regex(
        "\\b(?:om\\s*stop|stop\\s*om|emergency\\s*stop|cancel\\s*all|band\\s*karo|ruk\\s*jao)\\b|ओम\\s*स्टॉप|रुक\\s*जाओ"
    )

    private val confirmYesRegex = Regex(
        "\\b(?:yes|yeah|yep|yup|confirm|send|post|proceed|go\\s*ahead|haan|ha|ji|bhej\\s*do|kar\\s*do|ok|okay)\\b|हाँ|हां|भेज\\s*दो|कर\\s*दो"
    )

    private val confirmNoRegex = Regex(
        "\\b(?:no|nope|cancel|stop|abort|dont|don't|mat\\s*bhejo|nahi|na|ruko)\\b|नहीं|मत\\s*भेजो|रुक"
    )

    fun passesNoiseGate(
        peakRmsDb: Float,
        sensitivity: WakeSensitivity = WakeSensitivity.BALANCED,
        noiseGateEnabled: Boolean = true
    ): Boolean {
        if (!noiseGateEnabled) return true
        val minDb = when (sensitivity) {
            WakeSensitivity.STRICT -> 4.0f
            WakeSensitivity.BALANCED -> 2.2f
            WakeSensitivity.HIGH -> 0.8f
        }
        return peakRmsDb >= minDb
    }

    fun matchesWakePhrase(raw: String, sensitivity: WakeSensitivity = WakeSensitivity.BALANCED): Boolean {
        val lower = raw.lowercase(Locale.ROOT).trim()
        if (lower.isEmpty()) return false
        return when (sensitivity) {
            WakeSensitivity.STRICT -> strictWakeRegex.containsMatchIn(lower)
            WakeSensitivity.BALANCED -> balancedWakeRegex.containsMatchIn(lower)
            WakeSensitivity.HIGH -> highWakeRegex.containsMatchIn(lower)
        }
    }

    fun extractCommandAfterWake(raw: String, sensitivity: WakeSensitivity = WakeSensitivity.BALANCED): String {
        val lower = raw.lowercase(Locale.ROOT)
        val regex = when (sensitivity) {
            WakeSensitivity.STRICT -> strictWakeRegex
            WakeSensitivity.BALANCED -> balancedWakeRegex
            WakeSensitivity.HIGH -> highWakeRegex
        }
        val match = regex.find(lower) ?: return ""
        return raw.substring(match.range.last + 1).trim(' ', ',', '.', '!', '?')
    }

    fun isEmergencyStop(raw: String): Boolean {
        val lower = raw.lowercase(Locale.ROOT).trim()
        if (lower.isEmpty()) return false
        return emergencyStopRegex.containsMatchIn(lower)
    }

    fun parseConfirmationResponse(raw: String): Boolean? {
        val lower = raw.lowercase(Locale.ROOT).trim()
        if (lower.isEmpty()) return null
        if (isEmergencyStop(lower) || confirmNoRegex.containsMatchIn(lower)) return false
        if (confirmYesRegex.containsMatchIn(lower)) return true
        return null
    }
}
