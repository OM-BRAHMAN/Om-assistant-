package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contact_aliases")
data class ContactAliasEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val spokenName: String,
    val targetName: String,
    val appHint: String = "Any",
    val phoneNumber: String = ""
)

@Entity(tableName = "command_logs")
data class CommandLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val commandText: String,
    val intentSummary: String,
    val spokenReply: String,
    val stepsSummary: String,
    val succeeded: Boolean
)

@Entity(tableName = "memory_facts")
data class MemoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val detail: String,
    val category: String = "Preference",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_shortcuts")
data class VoiceShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val triggerPhrase: String,
    val expandedCommand: String,
    val usageCount: Int = 0,
    val lastUsedMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_transcripts")
data class CallTranscriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val contactName: String,
    val phoneNumber: String,
    val deliveredMessage: String,
    val recipientConfirmed: Boolean,
    val transcriptText: String,
    val summaryText: String,
    val callStatusLabel: String
)
