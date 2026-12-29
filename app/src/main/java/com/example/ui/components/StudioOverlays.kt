package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SnippetFolder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.PatchParser
import com.example.data.DeviceViewport
import com.example.data.ProjectEntity
import com.example.data.SecretConfig
import com.example.data.StudioBackdropMode
import com.example.data.StudioOverlay
import com.example.data.StudioTab
import com.example.data.ToastMessage
import com.example.engine.CodeMetricsEngine
import com.example.engine.CollabMode
import com.example.engine.CollabState
import com.example.engine.StudioHealthReport
import com.example.engine.StudioSnippet
import com.example.engine.StudioSnippetLibrary
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyGlass
import com.example.ui.theme.ArtyGlassBorder
import com.example.ui.theme.ArtyGold
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyHairlineBright
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyViolet
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono

@Composable
fun GlassModalBackdrop(
    onDismiss: () -> Unit,
    title: String,
    eyebrow: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBA04060C))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        val modalShape = RoundedCornerShape(18.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .shadow(24.dp, modalShape)
                .clip(modalShape)
                .background(ArtyGlass)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            ArtyCyan.copy(alpha = 0.65f),
                            ArtyViolet.copy(alpha = 0.55f),
                            ArtyGlassBorder
                        )
                    ),
                    shape = modalShape
                )
                .clickable(enabled = false) {}
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, color = ArtyCyan)
                    Text(title, style = MaterialTheme.typography.titleLarge, color = ArtyText)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("modal_close_button")) {
                    Icon(Icons.Filled.Close, "Close dialog", tint = ArtyMuted)
                }
            }
            HairlineDivider(Modifier.padding(vertical = 10.dp))
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                content()
            }
        }
    }
}

@Composable
fun StudioOverlayHost(
    state: StudioUiState,
    collabState: CollabState,
    onDismiss: () -> Unit,
    onSelectTab: (StudioTab) -> Unit,
    onSetViewport: (DeviceViewport) -> Unit,
    onClearConsole: () -> Unit,
    onRunTests: () -> Unit,
    onOpenOverlay: (StudioOverlay) -> Unit,
    onCreateFile: (String) -> Unit,
    onSaveSecrets: (SecretConfig) -> Unit,
    onClearSecrets: () -> Unit,
    onConnectCollab: (url: String, room: String, name: String) -> Unit,
    onStartCollabSim: () -> Unit,
    onDisconnectCollab: () -> Unit,
    onExportHtml: () -> Unit,
    onExportZip: () -> Unit,
    onExportJson: () -> Unit,
    onTriggerJsonRestore: () -> Unit,
    onResetSeed: () -> Unit,
    onSwitchProject: (String) -> Unit = {},
    onCreateProject: (name: String, clone: Boolean) -> Unit = { _, _ -> },
    onRenameProject: (projectId: String, name: String) -> Unit = { _, _ -> },
    onDeleteProject: (String) -> Unit = {},
    onOpenNetworkRecorder: () -> Unit = {},
    onPrefetchCache: () -> Unit = {},
    onToggleAutoFixLoop: () -> Unit = {},
    onClearNetwork: () -> Unit = {},
    onSetBackdropMode: (StudioBackdropMode) -> Unit = {},
    onCycleBackdropMode: () -> Unit = {},
    onToggleFloatingAi: () -> Unit = {},
    onCycleAura: () -> Unit = {},
    onToggleEdgeDock: () -> Unit = {},
    onToggleFloatingAiService: () -> Unit = {},
    onGlobalSearchChange: (String) -> Unit = {},
    onJumpToFile: (String) -> Unit = {},
    onInsertSnippet: (StudioSnippet) -> Unit = {},
    onFixIssueWithAi: (message: String, detail: String, file: String) -> Unit = { _, _, _ -> }
) {
    when (state.overlay) {
        StudioOverlay.NONE -> Unit
        StudioOverlay.PROJECTS -> ProjectsWorkspaceModal(
            projects = state.projects,
            activeProjectId = state.project.id,
            onDismiss = onDismiss,
            onSwitch = onSwitchProject,
            onCreate = onCreateProject,
            onRename = onRenameProject,
            onDelete = onDeleteProject
        )
        StudioOverlay.METRICS -> CodeMetricsModal(
            report = state.healthReport,
            onDismiss = onDismiss,
            onJumpToFile = { path ->
                onDismiss()
                onJumpToFile(path)
            },
            onFixIssue = { title, detail, path ->
                onDismiss()
                onFixIssueWithAi(title, detail, path)
            }
        )
        StudioOverlay.SNIPPETS -> SnippetsLibraryModal(
            onDismiss = onDismiss,
            onInsert = onInsertSnippet
        )
        StudioOverlay.GLOBAL_SEARCH -> GlobalSearchModal(
            query = state.globalSearchQuery,
            hits = state.globalSearchHits,
            onDismiss = onDismiss,
            onQueryChange = onGlobalSearchChange,
            onSelectHit = { path -> onJumpToFile(path) }
        )
        StudioOverlay.COMMAND_PALETTE -> CommandPaletteModal(
            onDismiss = onDismiss,
            onCommand = { action ->
                onDismiss()
                when (action) {
                    "projects" -> onOpenOverlay(StudioOverlay.PROJECTS)
                    "metrics" -> onOpenOverlay(StudioOverlay.METRICS)
                    "snippets" -> onOpenOverlay(StudioOverlay.SNIPPETS)
                    "global_search" -> onOpenOverlay(StudioOverlay.GLOBAL_SEARCH)
                    "cycle_backdrop" -> onCycleBackdropMode()
                    "floating_ai" -> onToggleFloatingAi()
                    "cycle_aura" -> onCycleAura()
                    "edge_dock_ai" -> onToggleEdgeDock()
                    "toggle_ai_service" -> onToggleFloatingAiService()
                    "tab_chat" -> onSelectTab(StudioTab.CHAT)
                    "tab_code" -> onSelectTab(StudioTab.CODE)
                    "tab_preview" -> onSelectTab(StudioTab.PREVIEW)
                    "tab_inspect" -> onSelectTab(StudioTab.INSPECT)
                    "network_recorder" -> onOpenNetworkRecorder()
                    "clear_network" -> onClearNetwork()
                    "tab_tests" -> onSelectTab(StudioTab.TESTS)
                    "tab_git" -> onSelectTab(StudioTab.GIT)
                    "new_file" -> onOpenOverlay(StudioOverlay.NEW_FILE)
                    "vp_mobile" -> onSetViewport(DeviceViewport.MOBILE)
                    "vp_tablet" -> onSetViewport(DeviceViewport.TABLET)
                    "vp_desktop" -> onSetViewport(DeviceViewport.DESKTOP)
                    "prefetch_cache" -> onPrefetchCache()
                    "toggle_autofix" -> onToggleAutoFixLoop()
                    "clear_console" -> onClearConsole()
                    "run_tests" -> { onRunTests(); onSelectTab(StudioTab.TESTS) }
                    "collab" -> onOpenOverlay(StudioOverlay.COLLAB)
                    "settings" -> onOpenOverlay(StudioOverlay.SETTINGS)
                    "export" -> onOpenOverlay(StudioOverlay.EXPORT)
                    "export_zip" -> onExportZip()
                    "reset_seed" -> onResetSeed()
                }
            }
        )
        StudioOverlay.SETTINGS -> SettingsSecretsModal(
            current = state.secretConfig,
            securityBadge = state.secretSecurityBadge,
            backdropMode = state.backdropMode,
            onSetBackdropMode = onSetBackdropMode,
            onDismiss = onDismiss,
            onSave = onSaveSecrets,
            onClearAll = onClearSecrets
        )
        StudioOverlay.COLLAB -> CollabHubModal(
            collabState = collabState,
            secretConfig = state.secretConfig,
            onDismiss = onDismiss,
            onConnect = onConnectCollab,
            onStartSim = onStartCollabSim,
            onDisconnect = onDisconnectCollab
        )
        StudioOverlay.EXPORT -> ExportModal(
            onDismiss = onDismiss,
            onExportHtml = onExportHtml,
            onExportZip = onExportZip,
            onExportJson = onExportJson,
            onRestoreJson = onTriggerJsonRestore,
            onResetSeed = onResetSeed
        )
        StudioOverlay.NEW_FILE -> NewFileModal(
            onDismiss = onDismiss,
            onCreate = onCreateFile
        )
        StudioOverlay.DIFF_VIEW -> {
            val patch = state.diffPatchTarget
            if (patch != null) {
                val lines = remember(patch.id) { PatchParser.computeUnifiedDiff(patch.oldContent, patch.newContent) }
                GlassModalBackdrop(
                    onDismiss = onDismiss,
                    eyebrow = "UNIFIED LINE DIFF",
                    title = patch.filePath
                ) {
                    UnifiedDiffView(lines = lines, modifier = Modifier.height(420.dp))
                }
            }
        }
    }
}

@Composable
private fun CommandPaletteModal(
    onDismiss: () -> Unit,
    onCommand: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val items = remember {
        listOf(
            "floating_ai" to "AI Service → Toggle Floating ASTRA Dock",
            "cycle_aura" to "Aura → Cycle Lighting Aura Gradient Preset",
            "edge_dock_ai" to "AI Service → Dock / Undock Orb to Screen Edge",
            "toggle_ai_service" to "AI Service → Enable / Pause Floating AI Service",
            "metrics" to "Analyze → Code Health & Complexity Metrics",
            "global_search" to "Search → Global Cross-File Search",
            "snippets" to "Library → Insert Code Snippet Template",
            "cycle_backdrop" to "Theme → Cycle Aurora Backdrop Intensity",
            "projects" to "Workspace → Switch / Create / Clone Projects",
            "tab_chat" to "Switch → AI Chat & Patch Stream",
            "tab_code" to "Switch → Virtual FS & Code Editor",
            "tab_preview" to "Switch → Live Sandbox Preview & Console",
            "tab_inspect" to "Switch → NestJS Route & DTO Inspector",
            "network_recorder" to "Open → Network Request Recorder / Replay",
            "tab_tests" to "Switch → Automated Testing Suite (+ JS DOM)",
            "tab_git" to "Switch → GitHub Sync & Branch Control",
            "run_tests" to "Action → Run Kotlin + Headless JS Tests",
            "toggle_autofix" to "Toggle → Auto-Fix Loop (Patch → Test → Repair)",
            "prefetch_cache" to "Action → Prefetch Offline Sandbox Runtime Cache",
            "new_file" to "Action → Create New File in Virtual FS",
            "collab" to "Open → Real-Time Collaboration (WebSocket / CRDT)",
            "vp_mobile" to "Viewport → Mobile (390×844)",
            "vp_tablet" to "Viewport → Tablet (768×1024)",
            "vp_desktop" to "Viewport → Desktop (100%)",
            "clear_console" to "Action → Clear Sandbox Console",
            "clear_network" to "Action → Clear Network Timeline",
            "settings" to "Open → Settings & Encrypted Secrets (Keystore)",
            "export" to "Open → Export & Backup Pipeline",
            "export_zip" to "Export → Download Full Project .ZIP",
            "reset_seed" to "Danger → Reset Workspace to v3.0 Seed"
        )
    }
    val filtered = items.filter { it.second.contains(query, ignoreCase = true) }

    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "CTRL / CMD + K",
        title = "COMMAND PALETTE"
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = ArtyLime, modifier = Modifier.size(16.dp)) },
            placeholder = { Text("Jump to tab, action, or export...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ArtyLime,
                unfocusedBorderColor = ArtyHairline,
                focusedContainerColor = ArtyBg,
                unfocusedContainerColor = ArtyBg
            ),
            modifier = Modifier.fillMaxWidth().testTag("command_palette_search")
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            filtered.forEach { (id, label) ->
                Surface(
                    color = ArtySurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArtyHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { onCommand(id) }
                ) {
                    Text(
                        text = label,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = ArtyText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectsWorkspaceModal(
    projects: List<ProjectEntity>,
    activeProjectId: String,
    onDismiss: () -> Unit,
    onSwitch: (String) -> Unit,
    onCreate: (name: String, clone: Boolean) -> Unit,
    onRename: (projectId: String, name: String) -> Unit,
    onDelete: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editingName by remember { mutableStateOf("") }

    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "MULTI-PROJECT ISOLATION · ROOM v4",
        title = "WORKSPACES (${projects.size})"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("New workspace name", style = MaterialTheme.typography.labelSmall) },
                placeholder = { Text("e.g. COMMERCE API", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("new_project_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwissActionButton(
                    label = "NEW SEED",
                    icon = Icons.Filled.Add,
                    accent = ArtyLime,
                    filled = true,
                    onClick = {
                        onCreate(newName.ifBlank { "WORKSPACE ${projects.size + 1}" }, false)
                        newName = ""
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "create_new_project_button"
                )
                SwissActionButton(
                    label = "CLONE ACTIVE",
                    icon = Icons.Filled.ContentCopy,
                    accent = ArtyCyan,
                    onClick = {
                        onCreate(newName.ifBlank { "CLONE ${projects.size + 1}" }, true)
                        newName = ""
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "clone_project_button"
                )
            }
            HairlineDivider()
            projects.forEach { proj ->
                val isActive = proj.id == activeProjectId
                val isEditing = editingId == proj.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isActive) ArtySurfaceAlt else ArtySurface)
                        .border(1.dp, if (isActive) ArtyLime else ArtyHairline)
                        .clickable(enabled = !isEditing) { onSwitch(proj.id) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isEditing) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = editingName,
                                onValueChange = { editingName = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                                modifier = Modifier.weight(1f)
                            )
                            SwissActionButton(
                                label = "OK",
                                accent = ArtyLime,
                                filled = true,
                                onClick = {
                                    onRename(proj.id, editingName)
                                    editingId = null
                                }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.Workspaces, null, tint = if (isActive) ArtyLime else ArtyMuted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = proj.name,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isActive) ArtyLime else ArtyText
                                    )
                                    Text(
                                        text = "${proj.id} · ${proj.activeModel}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 9.sp,
                                        color = ArtyMuted
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isActive) StatusTag("ACTIVE", ArtyLime)
                                IconButton(
                                    onClick = {
                                        editingId = proj.id
                                        editingName = proj.name
                                    }
                                ) {
                                    Icon(Icons.Filled.Edit, "Rename workspace", tint = ArtyCyan, modifier = Modifier.size(16.dp))
                                }
                                if (projects.size > 1) {
                                    IconButton(onClick = { onDelete(proj.id) }) {
                                        Icon(Icons.Filled.Delete, "Delete workspace", tint = ArtyError, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSecretsModal(
    current: SecretConfig,
    securityBadge: String,
    backdropMode: StudioBackdropMode,
    onSetBackdropMode: (StudioBackdropMode) -> Unit,
    onDismiss: () -> Unit,
    onSave: (SecretConfig) -> Unit,
    onClearAll: () -> Unit
) {
    var baseUrl by remember(current) { mutableStateOf(current.openaiBaseUrl) }
    var model by remember(current) { mutableStateOf(current.openaiModel) }
    var openaiKey by remember(current) { mutableStateOf(current.openaiApiKey) }
    var githubPat by remember(current) { mutableStateOf(current.githubPat) }
    var displayName by remember(current) { mutableStateOf(current.collabDisplayName) }

    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "ISOLATED STORE · $securityBadge",
        title = "SETTINGS & THEME"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Wallpaper, null, tint = ArtyViolet, modifier = Modifier.size(16.dp))
                Text("AMBIENT BACKDROP INTENSITY", style = MaterialTheme.typography.labelMedium, color = ArtyViolet)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                StudioBackdropMode.entries.forEach { mode ->
                    val selected = mode == backdropMode
                    Surface(
                        color = if (selected) ArtyCyan.copy(alpha = 0.22f) else ArtySurfaceAlt,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (selected) ArtyCyan else ArtyHairline),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("backdrop_mode_${mode.name}")
                            .clickable { onSetBackdropMode(mode) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = mode.label,
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) ArtyCyan else ArtyMuted
                            )
                        }
                    }
                }
            }
            HairlineDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .border(1.dp, ArtySuccess)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Security, null, tint = ArtySuccess, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusTag(securityBadge, ArtySuccess)
                    Text(
                        "BYOK keys & GitHub PAT are encrypted at rest via AES-256-GCM (AndroidKeyStore) and isolated from logs, Git, and exports.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtyText
                    )
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Collaborator Display Name", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = githubPat,
                onValueChange = { githubPat = it },
                label = { Text("GitHub Personal Access Token (PAT)", style = MaterialTheme.typography.labelSmall) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("secret_github_pat_input")
            )

            HairlineDivider()
            Text("OPENAI-COMPATIBLE BYOK (OPTIONAL)", style = MaterialTheme.typography.labelMedium, color = ArtyCyan)
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL (https://...)", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model ID", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = openaiKey,
                onValueChange = { openaiKey = it },
                label = { Text("API Key (BYOK)", style = MaterialTheme.typography.labelSmall) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwissActionButton(
                    label = "WIPE KEYS",
                    icon = Icons.Filled.DeleteForever,
                    accent = ArtyError,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f)
                )
                SwissActionButton(
                    label = "SAVE",
                    icon = Icons.Filled.Save,
                    accent = ArtyLime,
                    filled = true,
                    onClick = {
                        onSave(
                            current.copy(
                                openaiBaseUrl = baseUrl,
                                openaiModel = model,
                                openaiApiKey = openaiKey,
                                githubPat = githubPat,
                                collabDisplayName = displayName
                            )
                        )
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "save_secrets_button"
                )
            }
        }
    }
}

@Composable
private fun CollabHubModal(
    collabState: CollabState,
    secretConfig: SecretConfig,
    onDismiss: () -> Unit,
    onConnect: (url: String, room: String, name: String) -> Unit,
    onStartSim: () -> Unit,
    onDisconnect: () -> Unit
) {
    var relayUrl by remember(secretConfig.collabRelayUrl) { mutableStateOf(secretConfig.collabRelayUrl) }
    var roomId by remember(collabState.roomId) { mutableStateOf(collabState.roomId) }
    var displayName by remember(secretConfig.collabDisplayName) { mutableStateOf(secretConfig.collabDisplayName) }

    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "WEBSOCKET + LWW CRDT",
        title = "COLLABORATION HUB"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .border(1.dp, ArtyHairline)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("STATUS", style = MaterialTheme.typography.labelSmall, color = ArtyMuted)
                    Text(
                        text = collabState.mode.name,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = when (collabState.mode) {
                            CollabMode.LIVE_WEBSOCKET -> ArtySuccess
                            CollabMode.SIMULATED_PEERS -> ArtyWarn
                            CollabMode.ERROR -> ArtyError
                            else -> ArtyText
                        }
                    )
                }
                MetricCell("LAMPORT", "L:${collabState.lamportClock}", ArtyCyan)
            }

            collabState.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = ArtyError)
            }

            OutlinedTextField(
                value = relayUrl,
                onValueChange = { relayUrl = it },
                label = { Text("WebSocket Relay URL (wss://...)", style = MaterialTheme.typography.labelSmall) },
                placeholder = { Text("wss://relay.yourstudio.dev/ws", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("collab_url_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = roomId,
                    onValueChange = { roomId = it },
                    label = { Text("Room ID", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SwissActionButton(
                    label = "CONNECT WS",
                    icon = Icons.Filled.Link,
                    accent = ArtyLime,
                    filled = true,
                    onClick = { onConnect(relayUrl, roomId, displayName) },
                    modifier = Modifier.weight(1f),
                    testTag = "collab_connect_button"
                )
                if (collabState.mode != CollabMode.OFFLINE) {
                    SwissActionButton(
                        label = "DISCONNECT",
                        icon = Icons.Filled.LinkOff,
                        accent = ArtyError,
                        onClick = onDisconnect,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Clearly labeled single-device peer simulation demo button
            SwissActionButton(
                label = "SIMULATE 2 PEERS (LOCAL DEMO)",
                icon = Icons.Filled.Group,
                accent = ArtyWarn,
                onClick = onStartSim,
                modifier = Modifier.fillMaxWidth(),
                testTag = "collab_sim_button"
            )
            Text(
                "Local simulation previews multi-user cursors and CRDT clock ticks on this device when no external wss:// relay is configured.",
                style = MaterialTheme.typography.labelSmall,
                color = ArtyMuted
            )

            if (collabState.peers.isNotEmpty()) {
                HairlineDivider()
                Text("ACTIVE PEERS (${collabState.peers.size})", style = MaterialTheme.typography.labelMedium, color = ArtyCyan)
                collabState.peers.forEach { p ->
                    PeerAvatarChip(
                        name = p.displayName,
                        color = Color(p.colorHex),
                        subtitle = "${p.activeFilePath} Ln ${p.cursorLine}:${p.cursorCol}",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (collabState.recentEvents.isNotEmpty()) {
                HairlineDivider()
                Text("CRDT SYNC LOG", style = MaterialTheme.typography.labelMedium, color = ArtyLime)
                collabState.recentEvents.take(6).forEach { ev ->
                    Text(
                        text = "[L:${ev.lamportTs}] ${ev.peerName} · ${ev.filePath} — ${ev.summary}",
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = ArtyMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportModal(
    onDismiss: () -> Unit,
    onExportHtml: () -> Unit,
    onExportZip: () -> Unit,
    onExportJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onResetSeed: () -> Unit
) {
    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "ZERO-SECRET BUNDLES",
        title = "EXPORT & BACKUP"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "All exports automatically strip API keys, GitHub PATs, and .env* files.",
                style = MaterialTheme.typography.bodySmall,
                color = ArtyMuted
            )
            SwissActionButton("STANDALONE OFFLINE .HTML", onClick = onExportHtml, icon = Icons.Filled.Html, accent = ArtyLime, filled = true, modifier = Modifier.fillMaxWidth(), testTag = "export_html_button")
            SwissActionButton("FULL PROJECT .ZIP (VITE + TS)", onClick = onExportZip, icon = Icons.Filled.FolderZip, accent = ArtyCyan, modifier = Modifier.fillMaxWidth(), testTag = "export_zip_button")
            SwissActionButton("WORKSPACE BACKUP .JSON", onClick = onExportJson, icon = Icons.Filled.Download, accent = ArtyCyan, modifier = Modifier.fillMaxWidth(), testTag = "export_json_button")
            HairlineDivider()
            SwissActionButton("RESTORE FROM .JSON BACKUP", onClick = onRestoreJson, icon = Icons.Filled.Upload, accent = ArtyWarn, modifier = Modifier.fillMaxWidth(), testTag = "restore_json_button")
            SwissActionButton("RESET TO v3.0 SEED WORKSPACE", onClick = { onResetSeed(); onDismiss() }, icon = Icons.Filled.Restore, accent = ArtyError, modifier = Modifier.fillMaxWidth(), testTag = "reset_seed_button")
        }
    }
}

@Composable
private fun NewFileModal(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var path by remember { mutableStateOf("") }
    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "VIRTUAL FS",
        title = "CREATE NEW FILE"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("File path (e.g. tasks.controller.ts)", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("new_file_path_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("tasks.controller.ts", "Dashboard.tsx", "app.spec.ts").forEach { preset ->
                    Surface(
                        color = ArtySurfaceAlt,
                        border = BorderStroke(1.dp, ArtyHairline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { path = preset }
                    ) {
                        Text(
                            text = preset,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = ArtyCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            SwissActionButton(
                label = "CREATE FILE",
                icon = Icons.Filled.Code,
                accent = ArtyLime,
                filled = true,
                onClick = { onCreate(path) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "confirm_create_file_button"
            )
        }
    }
}

@Composable
private fun CodeMetricsModal(
    report: StudioHealthReport,
    onDismiss: () -> Unit,
    onJumpToFile: (String) -> Unit,
    onFixIssue: (message: String, detail: String, file: String) -> Unit
) {
    val scoreColor = when {
        report.score >= 85 -> ArtySuccess
        report.score >= 65 -> ArtyWarn
        else -> ArtyError
    }
    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "STATIC QUALITY ANALYZER",
        title = "CODE HEALTH & METRICS"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ArtySurfaceAlt)
                    .border(1.dp, scoreColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("WORKSPACE HEALTH SCORE", style = MaterialTheme.typography.labelSmall, color = ArtyMuted)
                    LinearProgressIndicator(
                        progress = { (report.score / 100f).coerceIn(0f, 1f) },
                        color = scoreColor,
                        trackColor = ArtyBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "${report.score}",
                    fontFamily = JetBrainsMono,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = scoreColor
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MetricCell("FILES", "${report.totalFiles}", ArtyCyan, Modifier.weight(1f))
                MetricCell("LOC", "${report.totalCodeLines}", ArtyLime, Modifier.weight(1f))
                MetricCell("ROUTES", "${report.totalRoutes}", ArtyViolet, Modifier.weight(1f))
                MetricCell("AVG CC", "${report.avgComplexity}", ArtyGold, Modifier.weight(1f))
            }

            HairlineDivider()
            Text(
                text = "ACTIONABLE FINDINGS (${report.issues.size})",
                style = MaterialTheme.typography.labelMedium,
                color = if (report.issues.isEmpty()) ArtySuccess else ArtyWarn
            )
            if (report.issues.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ArtySuccess.copy(alpha = 0.12f))
                        .border(1.dp, ArtySuccess.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = ArtySuccess, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("No strict-TS, secret, or guard issues detected.", style = MaterialTheme.typography.bodySmall, color = ArtyText)
                }
            } else {
                report.issues.forEach { issue ->
                    val issueColor = when (issue.severity) {
                        "HIGH" -> ArtyError
                        "MED" -> ArtyWarn
                        else -> ArtyCyan
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ArtySurfaceAlt)
                            .border(1.dp, issueColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                StatusTag(issue.severity, issueColor)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = issue.title,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ArtyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text("${issue.filePath} — ${issue.detail}", style = MaterialTheme.typography.bodySmall, color = ArtyMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SwissActionButton(
                                label = "OPEN FILE",
                                icon = Icons.Filled.Code,
                                accent = ArtyCyan,
                                onClick = { onJumpToFile(issue.filePath) },
                                modifier = Modifier.weight(1f)
                            )
                            SwissActionButton(
                                label = "FIX WITH AI",
                                icon = Icons.Filled.BugReport,
                                accent = ArtyLime,
                                filled = true,
                                onClick = { onFixIssue(issue.title, issue.detail, issue.filePath) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            HairlineDivider()
            Text("COMPLEXITY HOTSPOTS", style = MaterialTheme.typography.labelMedium, color = ArtyCyan)
            report.fileMetrics.take(8).forEach { fm ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ArtySurface)
                        .border(1.dp, ArtyHairline, RoundedCornerShape(8.dp))
                        .clickable { onJumpToFile(fm.path) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fm.path, fontFamily = JetBrainsMono, fontSize = 11.sp, color = ArtyText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${fm.codeLines} loc · ${fm.hooksCount} hooks", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
                    }
                    StatusTag("CC:${fm.complexity}", if (fm.complexity >= 18) ArtyWarn else ArtyCyan)
                }
            }
        }
    }
}

@Composable
private fun SnippetsLibraryModal(
    onDismiss: () -> Unit,
    onInsert: (StudioSnippet) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        StudioSnippetLibrary.snippets.filter {
            query.isBlank() ||
                it.title.contains(query, true) ||
                it.tag.contains(query, true) ||
                it.description.contains(query, true)
        }
    }
    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "REUSABLE BUILDING BLOCKS",
        title = "SNIPPET LIBRARY"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = ArtyCyan, modifier = Modifier.size(16.dp)) },
                placeholder = { Text("Filter templates (TSX, NEST, DTO, SPEC)...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("snippet_search_input")
            )
            filtered.forEach { snippet ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ArtySurfaceAlt)
                        .border(1.dp, ArtyHairlineBright, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.SnippetFolder, null, tint = ArtyCyan, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = snippet.title,
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArtyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusTag(snippet.tag, ArtyViolet)
                    }
                    Text(snippet.description, style = MaterialTheme.typography.bodySmall, color = ArtyMuted)
                    SwissActionButton(
                        label = "INSERT (${snippet.targetExtension})",
                        icon = Icons.Filled.Add,
                        accent = ArtyLime,
                        filled = true,
                        onClick = { onInsert(snippet) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "insert_snippet_${snippet.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun GlobalSearchModal(
    query: String,
    hits: List<CodeMetricsEngine.GlobalSearchHit>,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectHit: (String) -> Unit
) {
    GlassModalBackdrop(
        onDismiss = onDismiss,
        eyebrow = "CROSS-FILE GREP",
        title = "GLOBAL SEARCH"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = ArtyLime, modifier = Modifier.size(16.dp)) },
                placeholder = { Text("Search across all Virtual FS files...", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                modifier = Modifier.fillMaxWidth().testTag("global_search_input")
            )
            if (query.isBlank()) {
                Text(
                    "Type any symbol, route path, decorator, or variable to jump straight to its file.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ArtyMuted
                )
            } else if (hits.isEmpty()) {
                Text("No matches for \"$query\".", style = MaterialTheme.typography.bodySmall, color = ArtyWarn)
            } else {
                Text("${hits.size} MATCH(ES)", style = MaterialTheme.typography.labelSmall, color = ArtyCyan)
                hits.forEach { hit ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ArtySurfaceAlt)
                            .border(1.dp, ArtyHairline, RoundedCornerShape(10.dp))
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectHit(hit.filePath) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(hit.filePath, fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ArtyLime)
                            StatusTag("LN ${hit.lineNumber}", ArtyCyan)
                        }
                        Text(
                            text = hit.snippet,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            color = ArtyText.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GlassToastOverlay(
    toast: ToastMessage?,
    modifier: Modifier = Modifier
) {
    if (toast == null) return
    val color = if (toast.isError) ArtyError else ArtyLime
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .shadow(16.dp, shape)
            .clip(shape)
            .background(ArtyGlass)
            .border(1.dp, color.copy(alpha = 0.85f), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = toast.text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}
