package com.example.call

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ApiKeyVault
import com.example.data.CallTranscriptEntity
import com.example.data.OmDatabase
import com.example.data.OmLanguageMode
import com.example.data.OmPreferencesRepository
import com.example.voice.OmCommandCoordinator
import com.example.voice.OmElevenLabsSttClient
import com.example.voice.OmTtsEngine
import com.example.voice.WakePhraseMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

private const val TAG = "OmCallAgentManager"
private const val CALL_CHANNEL_ID = "om_call_summary_channel"
private const val CALL_NOTIFICATION_ID = 2002

enum class OmCallStatus(val label: String) {
    IDLE("Ready"),
    DIALING("Dialing Call"),
    CONNECTED_SPEAKER_RELAY("Call Active • Speaker Relay"),
    AI_SPEAKING("AI Assistant Speaking"),
    AWAITING_RECIPIENT_CONFIRM("Confirming Recipient Identity"),
    LISTENING_TRANSCRIPT("Listening for Recipient Reply"),
    SUMMARIZING("Generating Post-Call Summary"),
    COMPLETED("Interaction Complete"),
    ERROR("Call Attention Required")
}

data class CallTranscriptLine(
    val speaker: String,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ResolvedCallContact(
    val contactName: String,
    val phoneNumber: String,
    val sourceLabel: String
)

data class CallAgentSessionState(
    val isActive: Boolean = false,
    val contactName: String = "",
    val phoneNumber: String = "",
    val contactSource: String = "",
    val userDisplayName: String = "OM",
    val messageToDeliver: String = "",
    val callStatus: OmCallStatus = OmCallStatus.IDLE,
    val isAiSpeaking: Boolean = false,
    val isListeningTranscript: Boolean = false,
    val isSpeakerphoneEnabled: Boolean = false,
    val audioLevel: Float = 0f,
    val livePartialTranscript: String = "",
    val recipientConfirmed: Boolean = false,
    val messageDelivered: Boolean = false,
    val transcriptLines: List<CallTranscriptLine> = emptyList(),
    val postCallSummary: String = "",
    val statusDetail: String = "Start a voice call command or select a contact below.",
    val disclosureText: String = "Transparent AI disclosure active. No hidden call recording. Android restricts direct cellular uplink injection on non-system apps; use Speakerphone during the call for AI delivery and live Speech-to-Text transcription."
)

object OmCallAgentManager {

    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }

    private val _callState = MutableStateFlow(CallAgentSessionState())
    val callState: StateFlow<CallAgentSessionState> = _callState.asStateFlow()

    @Volatile
    private var ttsEngine: OmTtsEngine? = null
    private var transcriptRecognizer: SpeechRecognizer? = null
    private val elevenLabsSttClient by lazy { OmElevenLabsSttClient() }
    private var telephonyCallback: Any? = null

    @Suppress("DEPRECATION")
    private var legacyPhoneListener: PhoneStateListener? = null

    private fun getTts(context: Context): OmTtsEngine {
        return ttsEngine ?: synchronized(this) {
            ttsEngine ?: OmTtsEngine(context.applicationContext).also { ttsEngine = it }
        }
    }

    suspend fun resolveContact(context: Context, contactQuery: String): ResolvedCallContact {
        val rawQuery = contactQuery.trim()
        val cleanQuery = rawQuery
            .replace(Regex("\\b(ji|sir|bhai|please|ko)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { rawQuery }

        val digitsOnly = rawQuery.filter { it.isDigit() || it == '+' }
        if (digitsOnly.count { it.isDigit() } >= 7) {
            return ResolvedCallContact(
                contactName = cleanQuery.ifBlank { digitsOnly },
                phoneNumber = digitsOnly,
                sourceLabel = "Direct Number"
            )
        }

        val db = OmDatabase.getInstance(context)
        val aliases = withContext(Dispatchers.IO) { db.contactAliasDao().getAll() }
        val matchedAlias = aliases.firstOrNull { alias ->
            alias.spokenName.equals(cleanQuery, true) ||
                alias.targetName.equals(cleanQuery, true) ||
                cleanQuery.contains(alias.spokenName, true) ||
                alias.spokenName.contains(cleanQuery, true)
        }
        if (matchedAlias != null && matchedAlias.phoneNumber.isNotBlank()) {
            return ResolvedCallContact(
                contactName = matchedAlias.targetName.ifBlank { matchedAlias.spokenName },
                phoneNumber = matchedAlias.phoneNumber.trim(),
                sourceLabel = "Saved Contact Alias"
            )
        }

        val searchName = matchedAlias?.targetName?.ifBlank { cleanQuery } ?: cleanQuery
        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasContactsPerm && searchName.isNotBlank()) {
            val found = queryDeviceContacts(context, searchName)
            if (found != null) return found
        }

        return ResolvedCallContact(
            contactName = searchName.ifBlank { "Contact" },
            phoneNumber = "",
            sourceLabel = if (hasContactsPerm) "Not Found in Contacts" else "Contacts Permission Needed"
        )
    }

    private suspend fun queryDeviceContacts(context: Context, nameQuery: String): ResolvedCallContact? =
        withContext(Dispatchers.IO) {
            runCatching {
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
                val args = arrayOf("%$nameQuery%")
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    selection,
                    args,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                        val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                        val displayName = cursor.getString(nameIdx).orEmpty().trim()
                        val number = cursor.getString(numIdx).orEmpty().trim()
                        if (number.isNotBlank()) {
                            return@withContext ResolvedCallContact(
                                contactName = displayName.ifBlank { nameQuery },
                                phoneNumber = number,
                                sourceLabel = "Android Contacts"
                            )
                        }
                    }
                }
                null
            }.getOrNull()
        }

    fun startCallSession(
        context: Context,
        contact: ResolvedCallContact,
        messageToDeliver: String,
        userDisplayName: String
    ): Pair<Boolean, String> {
        val cleanNumber = contact.phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleanNumber.isBlank()) {
            _callState.update {
                it.copy(
                    isActive = true,
                    contactName = contact.contactName,
                    phoneNumber = "",
                    contactSource = contact.sourceLabel,
                    userDisplayName = userDisplayName,
                    messageToDeliver = messageToDeliver,
                    callStatus = OmCallStatus.ERROR,
                    statusDetail = "Phone number missing for ${contact.contactName}. Add it in Contact Aliases or grant Contacts access."
                )
            }
            return false to "Phone number missing for ${contact.contactName}"
        }

        val hasCallPhone = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intentAction = if (hasCallPhone) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val launched = runCatching {
            val intent = Intent(intentAction, Uri.parse("tel:$cleanNumber")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrElse { e ->
            Log.e(TAG, "Failed to launch call intent", e)
            false
        }

        if (!launched) {
            _callState.update {
                it.copy(
                    isActive = true,
                    contactName = contact.contactName,
                    phoneNumber = cleanNumber,
                    callStatus = OmCallStatus.ERROR,
                    statusDetail = "No Phone dialer available on this device."
                )
            }
            return false to "No dialer available"
        }

        registerPhoneStateObserver(context)
        val initialDetail = if (hasCallPhone) {
            "Call initiated to ${contact.contactName}. Turn on Speakerphone when answered, then tap AI Intro or Speak Message."
        } else {
            "Dialer opened for ${contact.contactName} (grant CALL_PHONE in Permissions for direct dialing)."
        }

        _callState.value = CallAgentSessionState(
            isActive = true,
            contactName = contact.contactName,
            phoneNumber = cleanNumber,
            contactSource = contact.sourceLabel,
            userDisplayName = userDisplayName.ifBlank { "OM" },
            messageToDeliver = messageToDeliver,
            callStatus = OmCallStatus.DIALING,
            statusDetail = initialDetail
        )
        return true to initialDetail
    }

    fun buildIntroAndIdentityPrompt(userDisplayName: String, contactName: String): String {
        val cleanUser = userDisplayName.ifBlank { "OM" }
        val cleanContact = contactName.ifBlank { "Sir" }
        return "Namaste, main $cleanUser ki automated AI assistant OM bol rahi hoon. Kya meri baat $cleanUser ke $cleanContact se ho rahi hai?"
    }

    fun buildUserMessagePrompt(userDisplayName: String, messageToDeliver: String): String {
        val cleanUser = userDisplayName.ifBlank { "OM" }
        val cleanMsg = messageToDeliver.ifBlank { "Wo abhi bahar hain aur ghar nahi aa paayenge." }
        return "Agar haan, toh $cleanUser abhi bahar hain: $cleanMsg"
    }

    fun speakAiIntroAndIdentityQuestion(context: Context) {
        val state = _callState.value
        val prompt = buildIntroAndIdentityPrompt(state.userDisplayName, state.contactName)
        speakCallLine(
            context = context,
            spokenText = prompt,
            nextStatus = OmCallStatus.AWAITING_RECIPIENT_CONFIRM,
            detailAfterSpeak = "AI intro delivered. Confirm recipient identity or listen for 'Haan / Yes'."
        )
    }

    fun confirmRecipientAndDeliverMessage(context: Context) {
        val state = _callState.value
        val msg = buildUserMessagePrompt(state.userDisplayName, state.messageToDeliver)
        _callState.update {
            it.copy(
                recipientConfirmed = true,
                messageDelivered = true
            )
        }
        speakCallLine(
            context = context,
            spokenText = msg,
            nextStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY,
            detailAfterSpeak = "Exact message delivered. Tap Listen Reply to transcribe recipient response."
        )
    }

    private fun speakCallLine(
        context: Context,
        spokenText: String,
        nextStatus: OmCallStatus,
        detailAfterSpeak: String
    ) {
        scope.launch {
            val prefs = OmPreferencesRepository(context.applicationContext).settingsFlow.first()
            appendTranscriptLine("OM AI Assistant", spokenText)
            _callState.update {
                it.copy(
                    callStatus = OmCallStatus.AI_SPEAKING,
                    isAiSpeaking = true,
                    statusDetail = "AI Assistant speaking..."
                )
            }
            getTts(context).speakAndAwait(
                text = spokenText,
                languageHint = prefs.languageMode.bcp47Tag,
                selectedVoiceId = prefs.selectedVoiceId,
                voicePitch = prefs.voicePitch,
                speechRate = prefs.speechRate
            )
            _callState.update {
                it.copy(
                    callStatus = nextStatus,
                    isAiSpeaking = false,
                    statusDetail = detailAfterSpeak
                )
            }
        }
    }

    fun toggleSpeakerphone(context: Context, enabled: Boolean) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            @Suppress("DEPRECATION")
            audio.isSpeakerphoneOn = enabled
            _callState.update { it.copy(isSpeakerphoneEnabled = enabled) }
        }
    }

    fun startRecipientTranscription(context: Context) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _callState.update {
                it.copy(statusDetail = "Microphone permission is required for live speech-to-text transcription.")
            }
            return
        }

        stopRecipientTranscription()
        _callState.update {
            it.copy(
                callStatus = OmCallStatus.LISTENING_TRANSCRIPT,
                isListeningTranscript = true,
                livePartialTranscript = "",
                statusDetail = "Listening via speakerphone mic — recipient replies appear below."
            )
        }

        scope.launch {
            val appCtx = context.applicationContext
            val prefs = OmPreferencesRepository(appCtx).settingsFlow.first()
            val elevenKey = ApiKeyVault(appCtx).getElevenLabsApiKey()
            if (prefs.elevenLabsSttEnabled && !elevenKey.isNullOrBlank()) {
                elevenLabsSttClient.startStreaming(
                    context = appCtx,
                    apiKey = elevenKey,
                    modelId = prefs.elevenLabsSttModel,
                    languageCode = prefs.elevenLabsLanguageCode,
                    noiseGateEnabled = prefs.noiseGateEnabled,
                    sensitivity = prefs.wakeSensitivity,
                    onAudioLevelDb = { rmsDb ->
                        val norm = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
                        _callState.update { it.copy(audioLevel = norm) }
                    },
                    onPartialTranscript = { text ->
                        _callState.update { it.copy(livePartialTranscript = text) }
                    },
                    onFinalTranscript = { text ->
                        _callState.update {
                            it.copy(
                                isListeningTranscript = false,
                                livePartialTranscript = "",
                                audioLevel = 0f,
                                callStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY
                            )
                        }
                        handleCapturedRecipientReply(appCtx, text)
                    },
                    onFallbackToAndroid = { _ ->
                        startAndroidCallRecognizer(appCtx, prefs.languageMode.bcp47Tag)
                    }
                )
            } else {
                startAndroidCallRecognizer(appCtx, prefs.languageMode.bcp47Tag)
            }
        }
    }

    private fun startAndroidCallRecognizer(context: Context, langTag: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _callState.update {
                it.copy(
                    isListeningTranscript = false,
                    callStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY,
                    statusDetail = "Android SpeechRecognizer is unavailable on this device."
                )
            }
            return
        }

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        transcriptRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _callState.update { it.copy(audioLevel = norm) }
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _callState.update { it.copy(audioLevel = 0f) }
            }

            override fun onError(error: Int) {
                stopRecipientTranscription()
                _callState.update {
                    it.copy(
                        callStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY,
                        isListeningTranscript = false,
                        audioLevel = 0f,
                        statusDetail = "Speech capture paused. Tap Listen Reply again to continue transcribing."
                    )
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isNotBlank()) {
                    _callState.update { it.copy(livePartialTranscript = text) }
                }
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                stopRecipientTranscription()
                _callState.update {
                    it.copy(
                        isListeningTranscript = false,
                        livePartialTranscript = "",
                        audioLevel = 0f,
                        callStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY
                    )
                }
                if (text.isNotBlank()) {
                    handleCapturedRecipientReply(context, text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (langTag == "en-IN") "hi-IN" else langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                stopRecipientTranscription()
                _callState.update {
                    it.copy(
                        isListeningTranscript = false,
                        statusDetail = "Unable to start speech recognizer while cellular audio is locked by OEM."
                    )
                }
            }
    }

    fun handleCapturedRecipientReply(context: Context, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        val speakerLabel = "${_callState.value.contactName.ifBlank { "Recipient" }} (Live STT)"
        appendTranscriptLine(speakerLabel, clean)

        val current = _callState.value
        val confirmed = WakePhraseMatcher.parseConfirmationResponse(clean) == true
        if (confirmed && !current.recipientConfirmed && !current.messageDelivered) {
            confirmRecipientAndDeliverMessage(context)
        } else {
            _callState.update {
                it.copy(statusDetail = "Transcribed reply from ${current.contactName}: \"$clean\"")
            }
        }
    }

    fun stopRecipientTranscription() {
        elevenLabsSttClient.stop()
        runCatching {
            transcriptRecognizer?.cancel()
            transcriptRecognizer?.destroy()
        }
        transcriptRecognizer = null
        _callState.update {
            it.copy(
                isListeningTranscript = false,
                audioLevel = 0f,
                livePartialTranscript = ""
            )
        }
    }

    fun finishAndSummarizeSession(context: Context) {
        stopRecipientTranscription()
        unregisterPhoneStateObserver(context)
        val snapshot = _callState.value
        if (snapshot.contactName.isBlank() && snapshot.transcriptLines.isEmpty()) return

        _callState.update {
            it.copy(
                callStatus = OmCallStatus.SUMMARIZING,
                statusDetail = "Generating post-call summary..."
            )
        }

        scope.launch {
            val prefs = OmPreferencesRepository(context.applicationContext).settingsFlow.first()
            val customKey = ApiKeyVault(context.applicationContext).getApiKey()
            val formattedTranscript = snapshot.transcriptLines.map { "${it.speaker}: ${it.text}" }

            val summary = OmCommandCoordinator.getPlanner().summarizeCallTranscript(
                contactName = snapshot.contactName.ifBlank { "Contact" },
                userDisplayName = snapshot.userDisplayName,
                deliveredMessage = snapshot.messageToDeliver,
                recipientConfirmed = snapshot.recipientConfirmed,
                transcriptLines = formattedTranscript,
                languageMode = prefs.languageMode,
                providerMode = prefs.aiProviderMode,
                customApiKey = customKey,
                customModelName = prefs.customGeminiModel
            )

            val transcriptJoined = formattedTranscript.joinToString("\n")
                .ifBlank { "No live utterances captured." }

            withContext(Dispatchers.IO) {
                OmDatabase.getInstance(context.applicationContext).callTranscriptDao().insert(
                    CallTranscriptEntity(
                        contactName = snapshot.contactName.ifBlank { "Contact" },
                        phoneNumber = snapshot.phoneNumber,
                        deliveredMessage = snapshot.messageToDeliver,
                        recipientConfirmed = snapshot.recipientConfirmed,
                        transcriptText = transcriptJoined,
                        summaryText = summary,
                        callStatusLabel = OmCallStatus.COMPLETED.label
                    )
                )
            }

            postCompletionNotification(context, snapshot.contactName, summary)

            _callState.update {
                it.copy(
                    isActive = false,
                    callStatus = OmCallStatus.COMPLETED,
                    postCallSummary = summary,
                    statusDetail = "Call summary saved and notification sent."
                )
            }
        }
    }

    private fun appendTranscriptLine(speaker: String, text: String) {
        _callState.update { current ->
            current.copy(
                transcriptLines = current.transcriptLines + CallTranscriptLine(speaker = speaker, text = text)
            )
        }
    }

    private fun registerPhoneStateObserver(context: Context) {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return

        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        unregisterPhoneStateObserver(context)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleTelephonyState(context, state)
                }
            }
            runCatching {
                tm.registerTelephonyCallback(Executors.newSingleThreadExecutor(), cb)
                telephonyCallback = cb
            }
        } else {
            @Suppress("DEPRECATION")
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    handleTelephonyState(context, state)
                }
            }
            runCatching {
                @Suppress("DEPRECATION")
                tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyPhoneListener = listener
            }
        }
    }

    private fun handleTelephonyState(context: Context, state: Int) {
        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                _callState.update {
                    if (it.isActive && it.callStatus == OmCallStatus.DIALING) {
                        it.copy(
                            callStatus = OmCallStatus.CONNECTED_SPEAKER_RELAY,
                            statusDetail = "Call off-hook. Enable Speakerphone & tap AI Intro to begin."
                        )
                    } else it
                }
            }

            TelephonyManager.CALL_STATE_IDLE -> {
                val active = _callState.value
                if (active.isActive && active.callStatus != OmCallStatus.DIALING &&
                    active.callStatus != OmCallStatus.COMPLETED &&
                    active.callStatus != OmCallStatus.SUMMARIZING
                ) {
                    finishAndSummarizeSession(context)
                }
            }
        }
    }

    private fun unregisterPhoneStateObserver(context: Context) {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val cb = telephonyCallback as? TelephonyCallback
            if (cb != null) {
                runCatching { tm.unregisterTelephonyCallback(cb) }
                telephonyCallback = null
            }
        } else {
            @Suppress("DEPRECATION")
            val listener = legacyPhoneListener
            if (listener != null) {
                runCatching {
                    @Suppress("DEPRECATION")
                    tm.listen(listener, PhoneStateListener.LISTEN_NONE)
                }
                legacyPhoneListener = null
            }
        }
    }

    private fun postCompletionNotification(context: Context, contactName: String, summary: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CALL_CHANNEL_ID,
                "Om Call Summaries",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies you when an AI-assisted call interaction completes."
            }
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            20,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("OM Call Complete • $contactName")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setContentIntent(openAppIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(CALL_NOTIFICATION_ID, notification)
    }
}
