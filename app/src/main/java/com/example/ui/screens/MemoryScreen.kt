package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Shortcut
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MemoryFactEntity
import com.example.data.VoiceShortcutEntity
import com.example.ui.components.HudGlassCard
import com.example.ui.components.HudSubScreenHeader
import com.example.ui.theme.CrimsonAlert

@Composable
fun MemoryScreen(
    memoryFacts: List<MemoryFactEntity>,
    voiceShortcuts: List<VoiceShortcutEntity>,
    onAddMemory: (title: String, detail: String, category: String) -> Unit,
    onDeleteMemory: (MemoryFactEntity) -> Unit,
    onAddShortcut: (trigger: String, expandedCommand: String) -> Unit,
    onDeleteShortcut: (VoiceShortcutEntity) -> Unit,
    onRunShortcut: (String) -> Unit,
    onClearAllMemory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var showAddShortcutDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HudSubScreenHeader(
            title = "Memory & Shortcuts",
            subtitle = "Editable personal preferences, facts, and custom voice macros",
            onBack = onBack,
            modifier = Modifier.widthIn(max = 680.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PERSONAL MEMORY (${memoryFacts.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (memoryFacts.isNotEmpty() || voiceShortcuts.isNotEmpty()) {
                            TextButton(
                                onClick = onClearAllMemory,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("clear_all_memory_button")
                            ) {
                                Text("Clear All", color = CrimsonAlert)
                            }
                        }
                        FilledTonalButton(
                            onClick = { showAddMemoryDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_memory_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(4.dp))
                            Text("Fact")
                        }
                    }
                }
            }

            if (memoryFacts.isEmpty()) {
                item {
                    HudGlassCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "No memory facts yet. Say \"Yaad rakhna mera favorite browser Chrome hai\" or tap + Fact.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(memoryFacts, key = { "fact_${it.id}" }) { fact ->
                    HudGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fact.title, style = MaterialTheme.typography.titleMedium)
                                Text(fact.detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(fact.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteMemory(fact) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_memory_button_${fact.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete fact", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOM VOICE SHORTCUTS (${voiceShortcuts.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FilledTonalButton(
                        onClick = { showAddShortcutDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_shortcut_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Shortcut")
                    }
                }
            }

            if (voiceShortcuts.isEmpty()) {
                item {
                    HudGlassCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Shortcut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Create voice shortcuts like \"Morning mode\" → \"Mere notifications padho aur volume 70% karo\".",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(voiceShortcuts, key = { "shortcut_${it.id}" }) { shortcut ->
                    HudGlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"${shortcut.triggerPhrase}\"", style = MaterialTheme.typography.titleMedium)
                                Text(shortcut.expandedCommand, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Used ${shortcut.usageCount} times", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onRunShortcut(shortcut.expandedCommand) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Run shortcut", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteShortcut(shortcut) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_shortcut_button_${shortcut.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete shortcut", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMemoryDialog) {
        var title by remember { mutableStateOf("") }
        var detail by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Preference") }

        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            title = { Text("Add Personal Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title (e.g. Home City)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_title_input")
                    )
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        label = { Text("Detail (e.g. Jaipur, India)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_detail_input")
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMemory(title, detail, category)
                        showAddMemoryDialog = false
                    },
                    enabled = title.isNotBlank() && detail.isNotBlank(),
                    modifier = Modifier.testTag("save_memory_confirm_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemoryDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddShortcutDialog) {
        var trigger by remember { mutableStateOf("") }
        var expanded by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddShortcutDialog = false },
            title = { Text("Add Voice Shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = trigger,
                        onValueChange = { trigger = it },
                        label = { Text("Spoken trigger (e.g. Morning mode)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_trigger_input")
                    )
                    OutlinedTextField(
                        value = expanded,
                        onValueChange = { expanded = it },
                        label = { Text("Full command to execute") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shortcut_command_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddShortcut(trigger, expanded)
                        showAddShortcutDialog = false
                    },
                    enabled = trigger.isNotBlank() && expanded.isNotBlank(),
                    modifier = Modifier.testTag("save_shortcut_confirm_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddShortcutDialog = false }) { Text("Cancel") }
            }
        )
    }
}
