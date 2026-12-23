package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StudioDomain
import com.example.data.UiState
import com.example.ui.theme.ItachiTokens
import kotlinx.coroutines.delay

@Composable
fun ScheduleScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    var dailyBriefEnabled by remember { mutableStateOf(false) }
    var focusSeconds by remember { mutableIntStateOf(25 * 60) }
    var timerRunning by remember { mutableStateOf(false) }

    LaunchedEffect(timerRunning) {
        while (timerRunning && focusSeconds > 0) {
            delay(1000L)
            focusSeconds--
        }
        if (focusSeconds == 0) timerRunning = false
    }

    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val pendingCount = tasks.count { it.status != "COMPLETED" }
    val doneCount = tasks.count { it.status == "COMPLETED" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("DISCIPLINE & PREDICT", "Schedule • Focus Timer • Proactive Suggestions", onBack = onBack) }

        item {
            TacticalCard(borderColor = ItachiTokens.colors.fastPath.copy(alpha = 0.45f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Timer, contentDescription = null, tint = ItachiTokens.colors.fastPath)
                        Text("Focus Session", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        String.format("%02d:%02d", focusSeconds / 60, focusSeconds % 60),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { timerRunning = !timerRunning },
                        modifier = Modifier.weight(1f).testTag("focus_timer_toggle_btn")
                    ) { Text(if (timerRunning) "Pause" else "Start 25m") }
                    OutlinedButton(
                        onClick = { timerRunning = false; focusSeconds = 25 * 60 },
                        modifier = Modifier.weight(1f)
                    ) { Text("Reset") }
                }
            }
        }

        item {
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Morning Briefing Routine", style = MaterialTheme.typography.titleMedium)
                        Text("WorkManager (battery/network aware) every 24 hours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = dailyBriefEnabled, onCheckedChange = {
                        dailyBriefEnabled = it
                        vm.toggleDailyBriefing(it)
                    })
                }
            }
        }

        item {
            TacticalCard(borderColor = ItachiTokens.colors.warning.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ItachiTokens.colors.warning)
                    Text("PREDICT Suggestion (Not Guaranteed Fact)", style = MaterialTheme.typography.titleSmall, color = ItachiTokens.colors.warning)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        pendingCount >= 5 -> "Suggestion: You have $pendingCount open tasks. Consider running a 25-minute focus sprint on your highest priority item first."
                        pendingCount > 0 -> "Suggestion: $pendingCount open task(s) and $doneCount completed. Marking tasks Overnight-Allowed lets ITACHI prepare drafts safely."
                        else -> "Suggestion: Queue your upcoming priorities in Tasks so tomorrow's briefing is populated."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            TacticalCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Summary Snapshot", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text("Open tasks: $pendingCount  •  Completed: $doneCount  •  Total routines/reminders: ${tasks.count { it.category != "TASK" }}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun ResearchScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val resState by vm.researchState.collectAsStateWithLifecycle()
    val studioState by vm.studioState.collectAsStateWithLifecycle()
    var topic by remember { mutableStateOf("") }
    val saved = (studioState as? UiState.Success)?.data.orEmpty().filter { it.domain == StudioDomain.RESEARCH.name }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("RESEARCH Engine", "Verified Facts vs Estimates vs Hypotheses", onBack = onBack) }
        item {
            TacticalCard {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Research topic or comparison question") },
                    modifier = Modifier.fillMaxWidth().testTag("research_topic_input"),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.runStructuredResearch(topic) },
                    enabled = topic.isNotBlank() && resState !is UiState.Loading,
                    modifier = Modifier.fillMaxWidth().testTag("research_run_btn")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Structured Research Brief")
                }
            }
        }

        item {
            when (val s = resState) {
                is UiState.Loading -> TacticalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Separating verified facts from estimates…")
                    }
                }
                is UiState.Success -> {
                    val r = s.data
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TacticalCard(borderColor = ItachiTokens.colors.verified) {
                            Text(r.title, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(r.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                        TacticalCard(borderColor = ItachiTokens.colors.verified.copy(alpha = 0.5f)) {
                            Text("VERIFIED FACTS", style = MaterialTheme.typography.labelMedium, color = ItachiTokens.colors.verified)
                            Text(r.verifiedFacts, style = MaterialTheme.typography.bodySmall)
                        }
                        TacticalCard(borderColor = ItachiTokens.colors.warning.copy(alpha = 0.5f)) {
                            Text("ESTIMATES", style = MaterialTheme.typography.labelMedium, color = ItachiTokens.colors.warning)
                            Text(r.estimates, style = MaterialTheme.typography.bodySmall)
                        }
                        TacticalCard(borderColor = ItachiTokens.colors.fastPath.copy(alpha = 0.5f)) {
                            Text("HYPOTHESES", style = MaterialTheme.typography.labelMedium, color = ItachiTokens.colors.fastPath)
                            Text(r.hypotheses, style = MaterialTheme.typography.bodySmall)
                        }
                        TacticalCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f)) {
                            Text("MISSING INFO (NEEDS LIVE VERIFICATION)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            Text(r.missingInfo, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                is UiState.Error -> TacticalCard(borderColor = MaterialTheme.colorScheme.error) {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                else -> {}
            }
        }

        if (saved.isNotEmpty()) {
            item { SectionLabel("Saved Research Briefs (${saved.size})") }
            items(saved, key = { it.id.ifBlank { it.title } }) { item ->
                TacticalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteStudioItem(item.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp)) }
                    }
                    Text(item.body.take(180), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun StudioWorkspaceScreen(
    vm: ItachiViewModel,
    domain: StudioDomain,
    onBack: () -> Unit
) {
    val draftState by vm.studioDraftState.collectAsStateWithLifecycle()
    val studioState by vm.studioState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }

    val saved = (studioState as? UiState.Success)?.data.orEmpty().filter { it.domain == domain.name }
    val isCreator = domain == StudioDomain.CREATOR

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = if (isCreator) "Creator Workspace" else "Developer Workspace",
                subtitle = if (isCreator) "Scripts • Content Calendar • Publishing Checklist" else "Specs • Architecture • Release Checklists",
                onBack = onBack
            )
        }
        item {
            TacticalCard {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project / Draft title") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(if (isCreator) "Video topic, hook, or script brief" else "Feature spec, bug, or release checklist request") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { vm.draftStudio(domain, prompt, title) },
                    enabled = prompt.isNotBlank() && draftState !is UiState.Loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(if (isCreator) Icons.Rounded.MovieCreation else Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCreator) "Draft Script & Checklist" else "Generate Technical Brief")
                }
            }
        }
        item {
            when (val s = draftState) {
                is UiState.Loading -> TacticalCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Drafting with Gemini…")
                    }
                }
                is UiState.Streaming -> TacticalCard(borderColor = MaterialTheme.colorScheme.primary) {
                    Text(s.text, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Success -> TacticalCard(borderColor = ItachiTokens.colors.verified) {
                    Text("SAVED DRAFT", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                    Text(s.data, style = MaterialTheme.typography.bodyMedium)
                }
                is UiState.Error -> TacticalCard(borderColor = MaterialTheme.colorScheme.error) {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                else -> {}
            }
        }
        if (saved.isNotEmpty()) {
            item { SectionLabel("Saved ${domain.label} Items (${saved.size})") }
            items(saved, key = { it.id.ifBlank { it.title } }) { item ->
                TacticalCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteStudioItem(item.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp)) }
                    }
                    Text(item.body.take(220), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
