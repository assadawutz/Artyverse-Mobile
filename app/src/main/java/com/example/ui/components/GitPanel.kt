package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyErrorDim
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySuccessDim
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.ArtyWarnDim
import com.example.ui.theme.JetBrainsMono

@Composable
fun GitPanel(
    state: StudioUiState,
    onUpdateConfig: (owner: String, repo: String, branch: String, commitMsg: String) -> Unit,
    onPull: () -> Unit,
    onPush: () -> Unit,
    onCreateBranch: (String) -> Unit,
    onGenerateCommitMsg: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var newBranchInput by remember { mutableStateOf("feat/studio-update") }
    val hasPat = state.secretConfig.githubPat.isNotBlank()
    val onProtectedBranch = state.gitBranch.trim().lowercase() in setOf("main", "master", "prod", "production")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            eyebrow = "HARDENED GITHUB SYNC",
            title = if (state.lastCommitSha != null) "SHA ${state.lastCommitSha.take(7)}" else "NOT SYNCED",
            trailing = {
                if (state.gitBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ArtyLime, strokeWidth = 2.dp)
                } else {
                    StatusTag(if (hasPat) "PAT READY" else "NO PAT", if (hasPat) ArtySuccess else ArtyWarn)
                }
            }
        )

        if (!hasPat) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtyWarnDim)
                    .border(1.dp, ArtyWarn)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Key, null, tint = ArtyWarn, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Add a GitHub PAT (repo scope) in Settings to pull private repos or push commits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ArtyWarn
                    )
                }
                Spacer(Modifier.width(8.dp))
                SwissActionButton("SECRETS", onClick = onOpenSettings, accent = ArtyWarn)
            }
        }

        // Actionable Error Banner
        state.gitError?.let { err ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtyErrorDim)
                    .border(1.dp, ArtyError)
                    .padding(10.dp)
            ) {
                Text("SYNC ERROR", style = MaterialTheme.typography.labelMedium, color = ArtyError)
                Spacer(Modifier.height(4.dp))
                Text(err, style = MaterialTheme.typography.bodySmall, color = ArtyText)
            }
        }

        // Success Banner
        state.gitStatusBanner?.let { ok ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySuccessDim)
                    .border(1.dp, ArtySuccess)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(ok, fontFamily = JetBrainsMono, fontSize = 11.sp, color = ArtySuccess)
            }
        }

        // Repository Inputs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.gitOwner,
                    onValueChange = { onUpdateConfig(it, state.gitRepo, state.gitBranch, state.gitCommitMessage) },
                    label = { Text("Owner", style = MaterialTheme.typography.labelSmall) },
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
                OutlinedTextField(
                    value = state.gitRepo,
                    onValueChange = { onUpdateConfig(state.gitOwner, it, state.gitBranch, state.gitCommitMessage) },
                    label = { Text("Repository", style = MaterialTheme.typography.labelSmall) },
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
            }
            OutlinedTextField(
                value = state.gitBranch,
                onValueChange = { onUpdateConfig(state.gitOwner, state.gitRepo, it, state.gitCommitMessage) },
                label = { Text("Target Branch", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (onProtectedBranch) ArtyWarn else ArtyCyan,
                    unfocusedBorderColor = ArtyHairline,
                    focusedContainerColor = ArtyBg,
                    unfocusedContainerColor = ArtyBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Main / Protected Branch Guardrail
            if (onProtectedBranch) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtyWarnDim)
                        .border(1.dp, ArtyWarn)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = ArtyWarn, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Committing directly to '${state.gitBranch}'",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArtyWarn
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newBranchInput,
                            onValueChange = { newBranchInput = it },
                            placeholder = { Text("feat/branch", style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ArtyWarn,
                                unfocusedBorderColor = ArtyHairline,
                                focusedContainerColor = ArtyBg,
                                unfocusedContainerColor = ArtyBg
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        SwissActionButton(
                            label = "BRANCH",
                            icon = Icons.Filled.AccountTree,
                            accent = ArtyWarn,
                            enabled = !state.gitBusy && hasPat,
                            onClick = { onCreateBranch(newBranchInput) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = state.gitCommitMessage,
                onValueChange = { onUpdateConfig(state.gitOwner, state.gitRepo, state.gitBranch, it) },
                label = { Text("Commit Message", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArtyLime,
                    unfocusedBorderColor = ArtyHairline,
                    focusedContainerColor = ArtyBg,
                    unfocusedContainerColor = ArtyBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SwissActionButton(
                    label = "AI MSG",
                    icon = Icons.Filled.AutoAwesome,
                    accent = ArtyCyan,
                    enabled = !state.gitBusy,
                    onClick = onGenerateCommitMsg,
                    modifier = Modifier.weight(1f),
                    testTag = "ai_commit_msg_button"
                )
                SwissActionButton(
                    label = "PULL",
                    icon = Icons.Filled.CloudDownload,
                    accent = ArtyCyan,
                    enabled = !state.gitBusy,
                    onClick = onPull,
                    modifier = Modifier.weight(1f),
                    testTag = "git_pull_button"
                )
                SwissActionButton(
                    label = "PUSH",
                    icon = Icons.Filled.CloudUpload,
                    accent = ArtyLime,
                    filled = true,
                    enabled = !state.gitBusy && hasPat,
                    onClick = onPush,
                    modifier = Modifier.weight(1f),
                    testTag = "git_push_button"
                )
            }
        }

        // Secret-Strip Preflight & Diff List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurface)
                .border(1.dp, ArtyHairline)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, null, tint = ArtySuccess, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SECRET-STRIP PREFLIGHT (${state.gitDiffs.size})", style = MaterialTheme.typography.labelMedium, color = ArtySuccess)
                }
            }
            Text(
                text = ".env*, keystores, API keys & PATs are auto-stripped before building any Git tree.",
                style = MaterialTheme.typography.bodySmall,
                color = ArtyMuted
            )
            HairlineDivider()
            state.gitDiffs.forEach { diff ->
                val col = when (diff.status) {
                    "ADDED" -> ArtySuccess
                    "STRIPPED" -> ArtyError
                    "DELETED" -> ArtyError
                    else -> ArtyWarn
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtySurfaceAlt)
                        .border(1.dp, ArtyHairline)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = diff.path,
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ArtyText
                    )
                    StatusTag(diff.status, col)
                }
            }
        }
    }
}
