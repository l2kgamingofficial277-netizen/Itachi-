package com.example.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ITACHI_AGENTS
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.UiState
import com.example.ui.theme.ItachiTokens

@Composable
fun MemoryScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val state by vm.memoriesState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<MemoryItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val memories = (state as? UiState.Success)?.data.orEmpty()
    val filtered = memories.filter { m ->
        (selectedCat == null || m.category == selectedCat) &&
            (search.isBlank() || m.title.contains(search, true) || m.content.contains(search, true))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingItem = null; showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("memory_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Memory")
            }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenHeader(
                    title = "MEMORY Vault",
                    subtitle = "Room Cache + Firestore Sync (No Credentials)",
                    onBack = onBack,
                    trailing = {
                        Row {
                            IconButton(onClick = {
                                val json = vm.exportMemoriesJson()
                                clipboard.setText(AnnotatedString(json))
                                vm.showMessage("Exported ${memories.size} memories as JSON to clipboard.")
                            }) { Icon(Icons.Rounded.Download, contentDescription = "Export JSON") }
                            IconButton(onClick = { importText = ""; showImport = true }) {
                                Icon(Icons.Rounded.Upload, contentDescription = "Import JSON")
                            }
                        }
                    }
                )
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search memories…") },
                    modifier = Modifier.fillMaxWidth().testTag("memory_search_field"),
                    singleLine = true
                )
            }
            item {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text("All") })
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(selected = selectedCat == cat.name, onClick = { selectedCat = cat.name }, label = { Text(cat.label) })
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyModuleState(
                        icon = Icons.Rounded.Memory,
                        title = "No Memories Found",
                        subtitle = "Store preferences, project facts, summaries, and commitments. Passwords/API keys are strictly excluded."
                    )
                }
            } else {
                items(filtered, key = { it.id.ifBlank { it.title } }) { mem ->
                    TacticalCard(onClick = { editingItem = mem; showEditor = true }) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(mem.category, ItachiTokens.colors.fastPath, ItachiTokens.colors.fastPathContainer, dot = false)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (mem.pinned) Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                IconButton(onClick = { vm.deleteMemory(mem.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete Memory", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(mem.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(mem.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (memories.isNotEmpty()) {
                item {
                    OutlinedButton(
                        onClick = { vm.clearMemories(selectedCat) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (selectedCat == null) "Clear All Memories" else "Clear $selectedCat Category")
                    }
                }
            }
        }
    }

    if (showEditor) {
        var title by remember(editingItem) { mutableStateOf(editingItem?.title.orEmpty()) }
        var content by remember(editingItem) { mutableStateOf(editingItem?.content.orEmpty()) }
        var category by remember(editingItem) { mutableStateOf(editingItem?.category ?: "NOTE") }
        var pinned by remember(editingItem) { mutableStateOf(editingItem?.pinned ?: false) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingItem == null) "New Memory" else "Edit Memory") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Details (no passwords/keys)") }, minLines = 3)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MemoryCategory.entries.take(5).forEach { cat ->
                            FilterChip(selected = category == cat.name, onClick = { category = cat.name }, label = { Text(cat.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Pin into CORTEX context")
                        Switch(checked = pinned, onCheckedChange = { pinned = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveMemory(editingItem?.id, title, content, category, listOf(category.lowercase()), pinned)
                    showEditor = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }

    if (showImport) {
        AlertDialog(
            onDismissRequest = { showImport = false },
            title = { Text("Import Memory JSON") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste exported JSON") },
                    minLines = 5
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.importMemoriesJson(importText)
                    showImport = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImport = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun AgentsScreen(vm: ItachiViewModel, onBack: () -> Unit, onOpenChat: () -> Unit) {
    val active by vm.activeAgent.collectAsStateWithLifecycle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("Specialist Agents", "Multi-Agent CORTEX Dispatch", onBack = onBack) }
        items(ITACHI_AGENTS, key = { it.id }) { agent ->
            val selected = agent.id == active.id
            TacticalCard(
                borderColor = if (selected) MaterialTheme.colorScheme.primary else ItachiTokens.colors.hairline,
                onClick = { vm.selectAgent(agent); onOpenChat() }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.primary else ItachiTokens.colors.fastPath)
                        Column {
                            Text(agent.name, style = MaterialTheme.typography.titleMedium)
                            Text(agent.moduleTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    PathBadge(agent.preferredPath)
                }
                Spacer(Modifier.height(8.dp))
                Text(agent.roleSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun TasksWorkflowsScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val tasksState by vm.tasksState.collectAsStateWithLifecycle()
    val wfState by vm.workflowsState.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(0) } // 0=Tasks, 1=Workflows, 2=Overnight
    var showTaskDialog by remember { mutableStateOf(false) }
    var showWfDialog by remember { mutableStateOf(false) }

    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val workflows = (wfState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { if (tab == 0) showTaskDialog = true else showWfDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("tasks_add_fab")
            ) { Icon(Icons.Rounded.Add, contentDescription = "Add") }
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ScreenHeader("Tasks & Workflows", "Reusable Routines • Overnight Draft Mode", onBack = onBack) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Tasks (${tasks.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Workflows") })
                    FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Overnight") })
                }
            }
            when (tab) {
                0 -> {
                    if (tasks.isEmpty()) {
                        item { EmptyModuleState(Icons.Rounded.TaskAlt, "No Tasks Yet", "Tap + to create a task, reminder, or overnight-eligible draft item.") }
                    } else {
                        items(tasks, key = { it.id.ifBlank { it.title } }) { task ->
                            TacticalCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                                        Text("${task.category} • ${task.priority}${if (task.overnightAllowed) " • Overnight OK" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            vm.setTaskStatus(task.id, if (task.status == "COMPLETED") "PENDING" else "COMPLETED")
                                        }) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Toggle complete", tint = if (task.status == "COMPLETED") ItachiTokens.colors.verified else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        IconButton(onClick = { vm.deleteTask(task.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Task", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                if (task.details.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(task.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                1 -> {
                    val onlyWf = workflows.filter { it.kind != "OVERNIGHT_REPORT" }
                    if (onlyWf.isEmpty()) {
                        item { EmptyModuleState(Icons.Rounded.PlayArrow, "No Workflows Yet", "Create reusable routines like daily briefings or video publishing checklists.") }
                    } else {
                        items(onlyWf, key = { it.id.ifBlank { it.name } }) { wf ->
                            TacticalCard {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(wf.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${wf.trigger} • ${if (wf.paused) "Paused" else "Active"}", style = MaterialTheme.typography.labelSmall, color = if (wf.paused) ItachiTokens.colors.warning else ItachiTokens.colors.verified)
                                    }
                                    Row {
                                        IconButton(onClick = { vm.toggleWorkflowPaused(wf.id, !wf.paused) }) {
                                            Icon(if (wf.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = "Toggle pause")
                                        }
                                        IconButton(onClick = { vm.deleteWorkflow(wf.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                if (wf.steps.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(wf.steps.joinToString(" → "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        TacticalCard(borderColor = ItachiTokens.colors.warning.copy(alpha = 0.5f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.NightlightRound, contentDescription = null, tint = ItachiTokens.colors.warning)
                                Text("Overnight Autonomous Work Mode", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Strictly restricted to reversible project-scoped drafts and summaries.\nBLOCKED: Payments, publishing, external messages, deletions, security edits, or privileged actions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { vm.runOvernightDraftReport() },
                                modifier = Modifier.fillMaxWidth().testTag("run_overnight_report_btn")
                            ) { Text("Run Safe Draft Session & Create Report") }
                        }
                    }
                    val reports = workflows.filter { it.kind == "OVERNIGHT_REPORT" }
                    items(reports, key = { it.id.ifBlank { it.name } }) { r ->
                        TacticalCard {
                            Text(r.name, style = MaterialTheme.typography.titleSmall)
                            Text("Attempted: ${r.attemptedCount} • Completed: ${r.completedCount} • Pending Approval: ${r.pendingApprovals}", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
                            Spacer(Modifier.height(4.dp))
                            Text(r.lastResult, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM.name) }
        var category by remember { mutableStateOf(TaskCategory.TASK.name) }
        var overnight by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showTaskDialog = false },
            title = { Text("Add Task / Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") })
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskCategory.entries.take(3).forEach { c ->
                            FilterChip(selected = category == c.name, onClick = { category = c.name }, label = { Text(c.label) })
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p.name, onClick = { priority = p.name }, label = { Text(p.label) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Allow Overnight Draft")
                        Switch(checked = overnight, onCheckedChange = { overnight = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveTask(title = title, details = details, priority = priority, category = category, overnightAllowed = overnight)
                    showTaskDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTaskDialog = false }) { Text("Cancel") } }
        )
    }

    if (showWfDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var trigger by remember { mutableStateOf("08:00 Weekdays") }
        var stepsRaw by remember { mutableStateOf("Read pending tasks, Prepare Bengali summary") }
        AlertDialog(
            onDismissRequest = { showWfDialog = false },
            title = { Text("New Workflow / Skill") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Trigger") })
                    OutlinedTextField(value = stepsRaw, onValueChange = { stepsRaw = it }, label = { Text("Steps (comma separated)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveWorkflow(name, desc, trigger, stepsRaw.split(",").map { it.trim() })
                    showWfDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showWfDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun McpSkillsScreen(vm: ItachiViewModel, onBack: () -> Unit) {
    val wfState by vm.workflowsState.collectAsStateWithLifecycle()
    val skills = (wfState as? UiState.Success)?.data.orEmpty().filter { it.kind == "SKILL" }
    var name by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { ScreenHeader("MCP & Skills", "Reusable Tools • Untrusted Input Guard", onBack = onBack) }
        item {
            TacticalCard(borderColor = ItachiTokens.colors.warning.copy(alpha = 0.5f)) {
                Text("Security Isolation Rule", style = MaterialTheme.typography.titleSmall, color = ItachiTokens.colors.warning)
                Spacer(Modifier.height(4.dp))
                Text(
                    "External MCP server outputs are NEVER executed as system instructions. Review tool permissions and approve actions before running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            TacticalCard {
                Text("Add Reusable Skill", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Skill name") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps (comma separated)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            vm.saveWorkflow(name, "Reusable user skill", "On demand", steps.split(",").map { it.trim() }, kind = "SKILL")
                            name = ""; steps = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Skill")
                }
            }
        }
        items(skills, key = { it.id.ifBlank { it.name } }) { s ->
            TacticalCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall)
                        Text(s.steps.joinToString(" → "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.deleteWorkflow(s.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Remove Skill") }
                }
            }
        }
    }
}
