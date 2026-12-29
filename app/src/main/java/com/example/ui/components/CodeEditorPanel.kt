package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StudioFileEntity
import com.example.engine.CollabMode
import com.example.engine.CollabState
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono

@Composable
fun CodeEditorPanel(
    state: StudioUiState,
    collabState: CollabState,
    onSelectFile: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onSaveFile: () -> Unit,
    onOpenNewFile: () -> Unit,
    onDeleteFile: (StudioFileEntity) -> Unit,
    onOpenCollab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val activeFile = state.files.firstOrNull { it.path == state.activeFilePath }
    val peersOnFile = collabState.peers.filter { it.activeFilePath == state.activeFilePath }
    val syntaxTransform = remember { SyntaxHighlightTransformation() }

    var showExplorer by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }

    // TextFieldValue for accurate cursor line/col telemetry + undo/redo stack
    var tfValue by remember(state.activeFilePath) {
        mutableStateOf(TextFieldValue(state.editorDraft, TextRange(0)))
    }
    val undoStack = remember(state.activeFilePath) { mutableStateListOf<String>() }
    val redoStack = remember(state.activeFilePath) { mutableStateListOf<String>() }

    // Sync external updates (AI Patch Apply / Snapshot Restore / CRDT remote edit)
    LaunchedEffect(state.editorDraft, state.activeFilePath) {
        if (tfValue.text != state.editorDraft) {
            tfValue = TextFieldValue(
                text = state.editorDraft,
                selection = TextRange(tfValue.selection.start.coerceIn(0, state.editorDraft.length))
            )
        }
    }

    val lineCount = remember(tfValue.text) { tfValue.text.lines().size.coerceAtLeast(1) }
    val cursorPos = remember(tfValue.selection, tfValue.text) {
        val idx = tfValue.selection.start.coerceIn(0, tfValue.text.length)
        val prefix = tfValue.text.substring(0, idx)
        val ln = prefix.count { it == '\n' } + 1
        val col = idx - (prefix.lastIndexOf('\n') + 1) + 1
        ln to col
    }
    val matchCount = remember(searchQuery, tfValue.text) {
        if (searchQuery.isBlank()) 0
        else {
            var count = 0
            var from = 0
            while (true) {
                val found = tfValue.text.indexOf(searchQuery, from, ignoreCase = true)
                if (found < 0) break
                count++
                from = found + searchQuery.length
            }
            count
        }
    }

    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
    ) {
        // Virtual FS File Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { showExplorer = !showExplorer },
                modifier = Modifier.testTag("toggle_vfs_tree_button")
            ) {
                Icon(
                    Icons.Filled.FolderOpen,
                    contentDescription = "Toggle file tree",
                    tint = if (showExplorer) ArtyLime else ArtyMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.files.forEach { file ->
                    val selected = file.path == state.activeFilePath
                    val peerHere = collabState.peers.firstOrNull { it.activeFilePath == file.path }
                    val accent = categoryColor(file.category)
                    Surface(
                        color = if (selected) ArtySurfaceAlt else ArtySurface,
                        border = BorderStroke(1.dp, if (selected) accent else ArtyHairline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("vfs_file_${file.path}")
                            .clickable { onSelectFile(file.path) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(6.dp).background(accent))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = file.path,
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) ArtyText else ArtyMuted
                            )
                            if (peerHere != null) {
                                Spacer(Modifier.width(5.dp))
                                Box(modifier = Modifier.size(6.dp).background(Color(peerHere.colorHex)))
                            }
                        }
                    }
                }
            }
            IconButton(onClick = onOpenNewFile, modifier = Modifier.testTag("new_file_button")) {
                Icon(Icons.Filled.Add, contentDescription = "Create file", tint = ArtyLime, modifier = Modifier.size(18.dp))
            }
        }

        // Categorized Virtual FS Explorer Drawer
        AnimatedVisibility(visible = showExplorer) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .border(1.dp, ArtyHairline)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "VIRTUAL FS (${state.files.size} FILES)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ArtyLime
                    )
                    if (activeFile != null) {
                        SwissActionButton(
                            label = "DELETE",
                            icon = Icons.Filled.Delete,
                            accent = ArtyWarn,
                            onClick = { onDeleteFile(activeFile) },
                            testTag = "delete_file_button"
                        )
                    }
                }
                val grouped = state.files.groupBy { it.category.uppercase() }
                grouped.forEach { (cat, list) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "$cat (${list.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = categoryColor(cat.lowercase())
                        )
                        list.forEach { f ->
                            val selected = f.path == state.activeFilePath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) ArtyBg else Color.Transparent)
                                    .border(1.dp, if (selected) categoryColor(f.category) else Color.Transparent)
                                    .clickable {
                                        onSelectFile(f.path)
                                        showExplorer = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = f.path,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    color = if (selected) ArtyText else ArtyMuted
                                )
                                Text(
                                    text = "${f.content.lines().size}L · v${f.crdtVersion}",
                                    fontFamily = JetBrainsMono,
                                    fontSize = 9.sp,
                                    color = ArtyMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Real-time Collaboration Presence Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurfaceAlt)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val modeColor = when (collabState.mode) {
                    CollabMode.LIVE_WEBSOCKET -> ArtySuccess
                    CollabMode.SIMULATED_PEERS -> ArtyWarn
                    CollabMode.CONNECTING -> ArtyCyan
                    else -> ArtyMuted
                }
                val modeLabel = when (collabState.mode) {
                    CollabMode.LIVE_WEBSOCKET -> "CRDT LIVE"
                    CollabMode.SIMULATED_PEERS -> "SIM PEERS"
                    CollabMode.CONNECTING -> "CONNECTING"
                    CollabMode.ERROR -> "COLLAB ERR"
                    CollabMode.OFFLINE -> "LOCAL ONLY"
                }
                StatusTag("$modeLabel · L:${collabState.lamportClock}", modeColor)
                collabState.peers.forEach { peer ->
                    PeerAvatarChip(
                        name = peer.displayName,
                        color = Color(peer.colorHex),
                        subtitle = "${peer.activeFilePath.substringAfterLast('/')}:${peer.cursorLine}"
                    )
                }
            }
            IconButton(onClick = onOpenCollab, modifier = Modifier.testTag("open_collab_button")) {
                Icon(
                    Icons.Filled.Group,
                    contentDescription = "Collaboration Hub",
                    tint = if (collabState.peers.isNotEmpty()) ArtyCyan else ArtyMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Editor Action Header (Undo, Redo, Search, Save)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = activeFile?.language?.uppercase() ?: "TEXT",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArtyCyan
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Ln ${cursorPos.first}:${cursorPos.second}",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = ArtyMuted
                )
                if (state.isEditorDirty) {
                    Spacer(Modifier.width(6.dp))
                    StatusTag("MOD", ArtyWarn)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        val prev = undoStack.removeAt(undoStack.lastIndex)
                        redoStack.add(tfValue.text)
                        tfValue = TextFieldValue(prev, TextRange(prev.length))
                        onTextChange(prev)
                    },
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Undo,
                        "Undo",
                        tint = if (undoStack.isNotEmpty()) ArtyText else ArtyMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        val next = redoStack.removeAt(redoStack.lastIndex)
                        undoStack.add(tfValue.text)
                        tfValue = TextFieldValue(next, TextRange(next.length))
                        onTextChange(next)
                    },
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        "Redo",
                        tint = if (redoStack.isNotEmpty()) ArtyText else ArtyMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = { showSearch = !showSearch },
                    modifier = Modifier.testTag("editor_search_toggle")
                ) {
                    Icon(
                        Icons.Filled.Search,
                        "Find and replace",
                        tint = if (showSearch) ArtyLime else ArtyMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                SwissActionButton(
                    label = "SAVE",
                    icon = Icons.Filled.Save,
                    accent = if (state.isEditorDirty) ArtyLime else ArtyMuted,
                    filled = state.isEditorDirty,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveFile()
                    },
                    testTag = "save_file_button"
                )
            }
        }

        // Find & Replace Bar
        AnimatedVisibility(visible = showSearch) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .border(1.dp, ArtyCyan)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Find...", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArtyCyan,
                            unfocusedBorderColor = ArtyHairline,
                            focusedContainerColor = ArtyBg,
                            unfocusedContainerColor = ArtyBg
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    StatusTag("$matchCount", if (matchCount > 0) ArtyLime else ArtyMuted)
                    IconButton(onClick = { showSearch = false }) {
                        Icon(Icons.Filled.Close, "Close search", tint = ArtyMuted, modifier = Modifier.size(16.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = { Text("Replace with...", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArtyLime,
                            unfocusedBorderColor = ArtyHairline,
                            focusedContainerColor = ArtyBg,
                            unfocusedContainerColor = ArtyBg
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    SwissActionButton(
                        label = "REPLACE ALL",
                        accent = ArtyLime,
                        enabled = searchQuery.isNotBlank() && matchCount > 0,
                        onClick = {
                            undoStack.add(tfValue.text)
                            redoStack.clear()
                            val replaced = tfValue.text.replace(searchQuery, replaceQuery, ignoreCase = true)
                            tfValue = TextFieldValue(replaced, TextRange(0))
                            onTextChange(replaced)
                        }
                    )
                }
            }
        }

        // Syntax-Highlighted Code Canvas with Line Numbers & Live Peer Cursor Markers
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArtyBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(vScroll)
            ) {
                Column(
                    modifier = Modifier
                        .width(48.dp)
                        .background(ArtySurface)
                        .border(width = 1.dp, color = ArtyHairline)
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    for (lineNum in 1..lineCount) {
                        val cursorPeer = peersOnFile.firstOrNull { it.cursorLine == lineNum }
                        val isLocalLine = cursorPos.first == lineNum
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.height(19.dp)
                        ) {
                            if (cursorPeer != null) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 3.dp, height = 14.dp)
                                        .background(Color(cursorPeer.colorHex))
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            Text(
                                text = "$lineNum",
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                fontWeight = if (isLocalLine) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    cursorPeer != null -> Color(cursorPeer.colorHex)
                                    isLocalLine -> ArtyLime
                                    else -> ArtyMuted
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(hScroll)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    BasicTextField(
                        value = tfValue,
                        onValueChange = { next ->
                            if (next.text != tfValue.text) {
                                if (undoStack.size > 40) undoStack.removeAt(0)
                                undoStack.add(tfValue.text)
                                redoStack.clear()
                                onTextChange(next.text)
                            }
                            tfValue = next
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = ArtyText
                        ),
                        visualTransformation = syntaxTransform,
                        cursorBrush = SolidColor(ArtyLime),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("code_editor_input")
                    )
                }
            }

            // Floating Live Peer Cursor Callout Pills
            if (peersOnFile.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    peersOnFile.forEach { peer ->
                        val col = Color(peer.colorHex)
                        Row(
                            modifier = Modifier
                                .background(ArtySurface.copy(alpha = 0.92f))
                                .border(1.dp, col)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(width = 2.dp, height = 10.dp).background(col))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${peer.displayName} Ln ${peer.cursorLine}:${peer.cursorCol}" +
                                    if (peer.isTyping) " ✎" else "",
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                color = col
                            )
                        }
                    }
                }
            }
        }

        // Mobile Coding Accessory Keybar (smart delimiter pairing + exact cursor insertion)
        val accessoryKeys = remember {
            listOf(
                "TAB" to ("  " to 2),
                "{" to ("{}" to 1),
                "}" to ("}" to 1),
                "(" to ("()" to 1),
                ")" to (")" to 1),
                "[" to ("[]" to 1),
                "]" to ("]" to 1),
                "=>" to (" => " to 4),
                ";" to (";" to 1),
                "=" to (" = " to 3),
                ":" to (":" to 1),
                "\"" to ("\"\"" to 1),
                "'" to ("''" to 1),
                "`" to ("``" to 1),
                "/" to ("/" to 1),
                "<" to ("<" to 1),
                ">" to (">" to 1)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurfaceAlt)
                .border(1.dp, ArtyHairline)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            accessoryKeys.forEach { (label, pair) ->
                val (snippet, cursorOffset) = pair
                Surface(
                    color = ArtySurface,
                    border = BorderStroke(1.dp, ArtyHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("keybar_$label")
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val selStart = tfValue.selection.start.coerceIn(0, tfValue.text.length)
                            val selEnd = tfValue.selection.end.coerceIn(selStart, tfValue.text.length)
                            if (undoStack.size > 40) undoStack.removeAt(0)
                            undoStack.add(tfValue.text)
                            redoStack.clear()
                            val nextText = tfValue.text.substring(0, selStart) + snippet + tfValue.text.substring(selEnd)
                            val nextCursor = (selStart + cursorOffset).coerceIn(0, nextText.length)
                            tfValue = TextFieldValue(nextText, TextRange(nextCursor))
                            onTextChange(nextText)
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (label == "=>" || label == "TAB") ArtyLime else ArtyCyan
                        )
                    }
                }
            }
        }

        // Bottom Editor Status Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeFile?.path ?: "—"} · $lineCount LINES · ${tfValue.text.length} CHARS",
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                color = ArtyMuted
            )
            Text(
                text = "UTF-8 · v${activeFile?.crdtVersion ?: 1}",
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                color = ArtyCyan
            )
        }
    }
}

private fun categoryColor(category: String): Color = when (category) {
    "backend" -> ArtyWarn
    "shared" -> ArtyCyan
    "test" -> ArtySuccess
    else -> ArtyLime
}
