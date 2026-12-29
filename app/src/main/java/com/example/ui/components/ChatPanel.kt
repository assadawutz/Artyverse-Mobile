package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.PatchParser
import com.example.data.AiProviderMode
import com.example.data.ArtyverseSeed
import com.example.data.ChatMessageEntity
import com.example.data.CodePatch
import com.example.data.PatchStatus
import com.example.data.SnapshotEntity
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyErrorDim
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyLimeDim
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono

@Composable
fun ChatPanel(
    state: StudioUiState,
    onSendPrompt: (String) -> Unit,
    onCancelStream: () -> Unit,
    onRetryLast: () -> Unit,
    onClearChat: () -> Unit,
    onSwitchModel: (String) -> Unit,
    onSwitchProvider: (AiProviderMode) -> Unit,
    onApplyPatch: (messageId: String, patch: CodePatch) -> Unit,
    onRevertPatch: (messageId: String, patch: CodePatch) -> Unit,
    onViewDiff: (CodePatch) -> Unit,
    onRestoreSnapshot: (SnapshotEntity) -> Unit,
    onToggleAutoFixLoop: () -> Unit = {},
    onStopAutoFixLoop: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showSnapshots by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.isStreaming) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
    ) {
        // Model & Snapshot Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(horizontal = 8.dp, vertical = 4.dp),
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
                // Provider switcher
                Surface(
                    color = if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) ArtyLimeDim else ArtySurfaceAlt,
                    border = BorderStroke(1.dp, if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) ArtyLime else ArtyHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val next = if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) {
                                AiProviderMode.OPENAI_COMPAT
                            } else {
                                AiProviderMode.FIREBASE_GEMINI
                            }
                            onSwitchProvider(next)
                        }
                ) {
                    Text(
                        text = if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) "GEMINI" else "OPENAI",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) ArtyLime else ArtyCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                if (state.aiProviderMode == AiProviderMode.FIREBASE_GEMINI) {
                    listOf("gemini-4-hydrogen" to "HYDROGEN", "gemini-3.5-flash-lite" to "FLASH-LITE").forEach { (id, label) ->
                        val active = state.selectedModel == id
                        Surface(
                            color = if (active) ArtySurfaceAlt else ArtyBg,
                            border = BorderStroke(1.dp, if (active) ArtyCyan else ArtyHairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSwitchModel(id) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) ArtyCyan else ArtyMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Auto-Fix Loop toggle chip
                Surface(
                    color = if (state.autoFixLoopEnabled) ArtyLimeDim else ArtyBg,
                    border = BorderStroke(1.dp, if (state.autoFixLoopEnabled) ArtyLime else ArtyHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_autofix_loop_button")
                        .clickable { onToggleAutoFixLoop() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.AutoFixHigh,
                            contentDescription = "Toggle Auto-Fix Loop",
                            tint = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (state.autoFixLoopEnabled) {
                                "AUTO-FIX ${state.autoFixAttempts}/${state.maxAutoFixAttempts}"
                            } else {
                                "AUTO-FIX"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted
                        )
                    }
                }
            }

            if (state.autoFixAttempts > 0 && state.isStreaming) {
                IconButton(onClick = onStopAutoFixLoop, modifier = Modifier.testTag("stop_autofix_button")) {
                    Icon(Icons.Filled.Stop, "Stop auto-fix", tint = ArtyError, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(
                onClick = { showSnapshots = !showSnapshots },
                modifier = Modifier.testTag("toggle_snapshots_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = "Snapshot history",
                    tint = if (showSnapshots) ArtyLime else ArtyMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onClearChat,
                modifier = Modifier.testTag("clear_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = "Clear chat",
                    tint = ArtyMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Snapshot Undo Strip
        if (showSnapshots) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurfaceAlt)
                    .border(1.dp, ArtyHairline)
                    .padding(10.dp)
            ) {
                Text(
                    text = "IMMUTABLE SNAPSHOTS (${state.snapshots.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArtyLime
                )
                Spacer(Modifier.height(6.dp))
                if (state.snapshots.isEmpty()) {
                    Text(
                        text = "Snapshots save automatically before every patch apply or Git pull.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtyMuted
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.snapshots.take(8).forEach { snap ->
                            Surface(
                                color = ArtySurface,
                                border = BorderStroke(1.dp, ArtyHairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onRestoreSnapshot(snap) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, null, tint = ArtyCyan, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = snap.label.take(22),
                                        fontFamily = JetBrainsMono,
                                        fontSize = 10.sp,
                                        color = ArtyText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.messages, key = { it.id }) { msg ->
                ChatMessageCard(
                    message = msg,
                    onApplyPatch = { patch -> onApplyPatch(msg.id, patch) },
                    onRevertPatch = { patch -> onRevertPatch(msg.id, patch) },
                    onViewDiff = onViewDiff,
                    onRetry = onRetryLast
                )
            }

            if (state.isStreaming) {
                item(key = "streaming_live") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ArtySurface)
                            .border(1.dp, ArtyLime)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = ArtyLime,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "STREAMING · ${state.selectedModel.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ArtyLime
                                )
                            }
                            SwissActionButton(
                                label = "CANCEL",
                                icon = Icons.Filled.Stop,
                                accent = ArtyError,
                                onClick = onCancelStream,
                                testTag = "cancel_stream_button"
                            )
                        }
                        if (state.streamingBuffer.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = state.streamingBuffer.takeLast(1400),
                                style = MaterialTheme.typography.bodySmall,
                                color = ArtyText
                            )
                        }
                    }
                }
            }
        }

        // Built-in Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArtyverseSeed.promptChips.forEach { chip ->
                Surface(
                    color = ArtySurfaceAlt,
                    border = BorderStroke(1.dp, ArtyHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chip_${chip.id}")
                        .clickable(enabled = !state.isStreaming) { onSendPrompt(chip.prompt) }
                ) {
                    Text(
                        text = chip.label,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = ArtyText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        maxLines = 1
                    )
                }
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Describe edits, NestJS routes, or tests...",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtyMuted
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = ArtyText),
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArtyLime,
                    unfocusedBorderColor = ArtyHairline,
                    focusedContainerColor = ArtyBg,
                    unfocusedContainerColor = ArtyBg,
                    cursorColor = ArtyLime
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_prompt_input")
            )
            Spacer(Modifier.width(8.dp))
            SwissActionButton(
                label = if (state.isStreaming) "STOP" else "RUN",
                icon = if (state.isStreaming) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                accent = if (state.isStreaming) ArtyError else ArtyLime,
                filled = true,
                onClick = {
                    if (state.isStreaming) {
                        onCancelStream()
                    } else if (inputText.isNotBlank()) {
                        val prompt = inputText
                        inputText = ""
                        onSendPrompt(prompt)
                    }
                },
                testTag = "chat_send_button"
            )
        }
    }
}

@Composable
private fun ChatMessageCard(
    message: ChatMessageEntity,
    onApplyPatch: (CodePatch) -> Unit,
    onRevertPatch: (CodePatch) -> Unit,
    onViewDiff: (CodePatch) -> Unit,
    onRetry: () -> Unit
) {
    val isUser = message.role == "user"
    val patches = remember(message.patchesJson) { PatchParser.patchesFromJson(message.patchesJson) }
    val borderColor = when {
        message.isError -> ArtyError
        isUser -> ArtyCyan
        else -> ArtyHairline
    }
    val bg = when {
        message.isError -> ArtyErrorDim
        isUser -> ArtySurfaceAlt
        else -> ArtySurface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .border(1.dp, borderColor)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = if (isUser) ArtyCyan else if (message.isError) ArtyError else ArtyLime,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isUser) "ARCHITECT" else message.modelTag.ifBlank { "ASSISTANT" },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isUser) ArtyCyan else if (message.isError) ArtyError else ArtyLime
                )
            }
            if (message.isError) {
                SwissActionButton(
                    label = "RETRY",
                    icon = Icons.Filled.Refresh,
                    accent = ArtyError,
                    onClick = onRetry,
                    testTag = "retry_ai_button"
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (isUser || message.isError) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.isError) ArtyError else ArtyText
            )
        } else {
            MarkdownProseView(
                raw = message.content,
                textColor = ArtyText
            )
        }

        if (patches.isNotEmpty()) {
            val pendingPatches = patches.filter { it.status == PatchStatus.PENDING }
            if (pendingPatches.size >= 2) {
                Spacer(Modifier.height(10.dp))
                SwissActionButton(
                    label = "APPLY ALL (${pendingPatches.size})",
                    icon = Icons.Filled.Check,
                    accent = ArtyLime,
                    filled = true,
                    onClick = { pendingPatches.forEach(onApplyPatch) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "apply_all_patches_button"
                )
            }
            Spacer(Modifier.height(10.dp))
            patches.forEach { patch ->
                PatchCard(
                    patch = patch,
                    onApply = { onApplyPatch(patch) },
                    onRevert = { onRevertPatch(patch) },
                    onViewDiff = { onViewDiff(patch) }
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PatchCard(
    patch: CodePatch,
    onApply: () -> Unit,
    onRevert: () -> Unit,
    onViewDiff: () -> Unit
) {
    var inlineDiffOpen by remember(patch.id) { mutableStateOf(false) }
    val diffLines = remember(patch.id, inlineDiffOpen) {
        if (inlineDiffOpen) PatchParser.computeUnifiedDiff(patch.oldContent, patch.newContent) else emptyList()
    }
    val isCreate = patch.oldContent == null
    val statusColor = when (patch.status) {
        PatchStatus.PENDING -> if (isCreate) ArtyCyan else ArtyWarn
        PatchStatus.APPLIED -> ArtySuccess
        PatchStatus.REVERTED -> ArtyMuted
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ArtyBg)
            .border(1.dp, statusColor)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                StatusTag(
                    label = when (patch.status) {
                        PatchStatus.APPLIED -> "APPLIED"
                        PatchStatus.REVERTED -> "REVERTED"
                        PatchStatus.PENDING -> if (isCreate) "CREATED" else "UPDATED"
                    },
                    color = statusColor
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = patch.filePath,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = ArtyText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (patch.secretStrippedCount > 0) {
                StatusTag("SECRET SCRUBBED", ArtyError)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (patch.status != PatchStatus.APPLIED) {
                SwissActionButton(
                    label = "APPLY",
                    icon = Icons.Filled.Check,
                    accent = ArtyLime,
                    filled = true,
                    onClick = onApply,
                    testTag = "apply_patch_${patch.filePath}"
                )
            } else {
                SwissActionButton(
                    label = "REVERT",
                    icon = Icons.AutoMirrored.Filled.Undo,
                    accent = ArtyWarn,
                    onClick = onRevert,
                    testTag = "revert_patch_${patch.filePath}"
                )
            }
            SwissActionButton(
                label = if (inlineDiffOpen) "HIDE DIFF" else "INLINE DIFF",
                icon = if (inlineDiffOpen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                accent = ArtyCyan,
                onClick = { inlineDiffOpen = !inlineDiffOpen },
                testTag = "inline_diff_patch_${patch.filePath}"
            )
            SwissActionButton(
                label = "MODAL",
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                accent = ArtyMuted,
                onClick = onViewDiff,
                testTag = "diff_patch_${patch.filePath}"
            )
        }
        AnimatedVisibility(visible = inlineDiffOpen) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                UnifiedDiffView(
                    lines = diffLines,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .border(1.dp, ArtyHairline)
                )
            }
        }
    }
}
