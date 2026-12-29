package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NetworkRequestRecord
import com.example.ui.StudioUiState
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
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
fun InspectPanel(
    state: StudioUiState,
    onSelectRoute: (String) -> Unit,
    onToggleAuth: () -> Unit,
    onUpdateBearer: (String) -> Unit,
    onUpdatePayload: (String) -> Unit,
    onExecuteRoute: (String?) -> Unit,
    onResetMockDb: () -> Unit,
    modifier: Modifier = Modifier,
    onSetSubTab: (String) -> Unit = {},
    onReplayRequest: (NetworkRequestRecord) -> Unit = {},
    onConvertToSpec: (NetworkRequestRecord) -> Unit = {},
    onClearNetwork: () -> Unit = {}
) {
    val selectedRoute = state.parsedRoutes.firstOrNull { it.id == state.selectedRouteId }
    var pathOverride by remember(selectedRoute?.id) {
        mutableStateOf(
            selectedRoute?.fullPath?.replace(
                ":id",
                if (selectedRoute.basePath.contains("users")) "u_01" else "t_01"
            ).orEmpty()
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(
            eyebrow = "NESTJS AST & NETWORK",
            title = "${state.parsedRoutes.size} ROUTES · ${state.networkRequests.size} REQ"
        )

        // 3-way Sub-tab bar: TESTER | NETWORK | MOCK DB
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ArtySurfaceAlt)
                .border(1.dp, ArtyHairline)
        ) {
            listOf(
                "TESTER" to "TESTER",
                "NETWORK" to "NET (${state.networkRequests.size})",
                "MOCK_DB" to "MOCK DB"
            ).forEach { (id, label) ->
                val active = state.inspectSubTab == id
                Surface(
                    color = if (active) ArtySurface else ArtySurfaceAlt,
                    border = BorderStroke(1.dp, if (active) ArtyLime else ArtyHairline),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("inspect_subtab_$id")
                        .clickable { onSetSubTab(id) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) ArtyLime else ArtyMuted,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        if (state.inspectSubTab == "NETWORK") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("HTTP TIMELINE (${state.networkRequests.size})", style = MaterialTheme.typography.labelLarge, color = ArtyCyan)
                SwissActionButton(
                    label = "CLEAR",
                    icon = Icons.Filled.DeleteSweep,
                    accent = ArtyMuted,
                    enabled = state.networkRequests.isNotEmpty(),
                    onClick = onClearNetwork,
                    testTag = "clear_network_button"
                )
            }
            if (state.networkRequests.isEmpty()) {
                EmptyPanelHint(
                    icon = Icons.Filled.Http,
                    title = "No Requests Captured",
                    subtitle = "Interact with the Live Sandbox or execute a route in TESTER to record HTTP traffic for Replay or Spec generation."
                )
            } else {
                state.networkRequests.forEach { rec ->
                    NetworkRequestCard(
                        record = rec,
                        onReplay = { onReplayRequest(rec) },
                        onToSpec = { onConvertToSpec(rec) }
                    )
                }
            }
            return@Column
        }

        if (state.inspectSubTab == "MOCK_DB") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PROJECT MOCK DB", style = MaterialTheme.typography.labelLarge, color = ArtyLime)
                SwissActionButton(
                    label = "RESET SEED",
                    icon = Icons.Filled.Restore,
                    accent = ArtyWarn,
                    onClick = onResetMockDb,
                    testTag = "reset_mock_db_button"
                )
            }
            state.mockDb.forEach { (colKey, json) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtySurface)
                        .border(1.dp, ArtyHairline)
                        .padding(10.dp)
                ) {
                    Text(colKey, fontFamily = JetBrainsMono, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ArtyCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = json,
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        color = ArtyText
                    )
                }
            }
            return@Column
        }

        // Parsed Route Chips
        if (state.parsedRoutes.isEmpty()) {
            EmptyPanelHint(
                icon = Icons.Filled.Storage,
                title = "No Controllers Found",
                subtitle = "Add a *.controller.ts file with @Controller() decorators to inspect and test endpoints."
            )
            return@Column
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.parsedRoutes.forEach { route ->
                val active = route.id == selectedRoute?.id
                val verbColor = when (route.method) {
                    "GET" -> ArtyCyan
                    "POST" -> ArtySuccess
                    "PATCH" -> ArtyWarn
                    "DELETE" -> ArtyError
                    else -> ArtyMuted
                }
                Surface(
                    color = if (active) ArtySurfaceAlt else ArtySurface,
                    border = BorderStroke(1.dp, if (active) ArtyLime else ArtyHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("route_${route.method}_${route.fullPath}")
                        .clickable { onSelectRoute(route.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            StatusTag(route.method, verbColor)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = route.fullPath,
                                fontFamily = JetBrainsMono,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = ArtyText
                            )
                        }
                        if (route.requiresAuth) {
                            Icon(Icons.Filled.Lock, "JWT Guard required", tint = ArtyWarn, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        // Auth Guard Simulator & Payload Builder
        if (selectedRoute != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurface)
                    .border(1.dp, ArtyHairline)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (state.inspectAuthEnabled) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            null,
                            tint = if (state.inspectAuthEnabled) ArtySuccess else ArtyWarn,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.inspectAuthEnabled) "BEARER JWT: ON" else "BEARER JWT: OFF (401 TEST)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.inspectAuthEnabled) ArtySuccess else ArtyWarn
                        )
                    }
                    Switch(
                        checked = state.inspectAuthEnabled,
                        onCheckedChange = { onToggleAuth() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ArtyBg,
                            checkedTrackColor = ArtyLime,
                            uncheckedThumbColor = ArtyMuted,
                            uncheckedTrackColor = ArtyBg
                        ),
                        modifier = Modifier.testTag("jwt_guard_switch")
                    )
                }

                if (state.inspectAuthEnabled) {
                    OutlinedTextField(
                        value = state.inspectBearerToken,
                        onValueChange = onUpdateBearer,
                        label = { Text("Simulated JWT Token", style = MaterialTheme.typography.labelSmall) },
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
                }

                OutlinedTextField(
                    value = pathOverride,
                    onValueChange = { pathOverride = it },
                    label = { Text("Target Path", style = MaterialTheme.typography.labelSmall) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArtyCyan,
                        unfocusedBorderColor = ArtyHairline,
                        focusedContainerColor = ArtyBg,
                        unfocusedContainerColor = ArtyBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedRoute.method == "POST" || selectedRoute.method == "PATCH") {
                    if (selectedRoute.dtoSchema != null) {
                        Text(
                            text = "DTO SCHEMA: ${selectedRoute.dtoSchema.className} (${selectedRoute.dtoSchema.fields.joinToString { if (it.optional) "${it.name}?" else it.name }})",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArtyCyan
                        )
                    }
                    OutlinedTextField(
                        value = state.inspectPayload,
                        onValueChange = onUpdatePayload,
                        label = { Text("JSON Body (DTO validated)", style = MaterialTheme.typography.labelSmall) },
                        minLines = 3,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArtyLime,
                            unfocusedBorderColor = ArtyHairline,
                            focusedContainerColor = ArtyBg,
                            unfocusedContainerColor = ArtyBg
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("inspect_payload_input")
                    )
                }

                SwissActionButton(
                    label = "SEND ${selectedRoute.method} REQUEST",
                    icon = Icons.Filled.PlayArrow,
                    accent = ArtyLime,
                    filled = true,
                    onClick = { onExecuteRoute(pathOverride) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "execute_route_button"
                )
            }
        }

        // Response Panel
        state.inspectResponse?.let { resp ->
            val statusColor = when {
                resp.status in 200..299 -> ArtySuccess
                resp.status == 401 -> ArtyWarn
                else -> ArtyError
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtySurface)
                    .border(1.dp, statusColor)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusTag("${resp.status} ${resp.statusText}", statusColor)
                        StatusTag("${resp.latencyMs}ms", ArtyCyan)
                    }
                    if (resp.guardTriggered) {
                        StatusTag("GUARD BLOCKED", ArtyWarn)
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    resp.headers.forEach { (k, v) ->
                        Text(
                            text = "$k: $v",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = ArtyMuted
                        )
                    }
                }
                HairlineDivider()
                Text(
                    text = resp.bodyJson,
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = ArtyText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtyBg)
                        .border(1.dp, ArtyHairline)
                        .padding(10.dp)
                        .horizontalScroll(rememberScrollState())
                )
            }
        }
    }
}

@Composable
private fun NetworkRequestCard(
    record: NetworkRequestRecord,
    onReplay: () -> Unit,
    onToSpec: () -> Unit
) {
    var expanded by remember(record.id) { mutableStateOf(false) }
    val statusColor = when {
        record.status in 200..299 -> ArtySuccess
        record.status == 401 -> ArtyWarn
        else -> ArtyError
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ArtySurface)
            .border(1.dp, statusColor.copy(alpha = 0.7f))
            .clickable { expanded = !expanded }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                StatusTag(record.method, ArtyCyan)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = record.url,
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArtyText,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusTag("${record.status}", statusColor)
                Text("${record.latencyMs}ms", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusTag(record.source, if (record.source == "SANDBOX") ArtyLime else ArtyMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SwissActionButton(
                    label = "REPLAY",
                    icon = Icons.Filled.Replay,
                    accent = ArtyCyan,
                    onClick = onReplay,
                    testTag = "replay_req_${record.id}"
                )
                SwissActionButton(
                    label = "TO SPEC",
                    icon = Icons.Filled.Science,
                    accent = ArtyLime,
                    onClick = onToSpec,
                    testTag = "spec_req_${record.id}"
                )
            }
        }
        if (expanded) {
            HairlineDivider()
            if (record.headers.isNotEmpty()) {
                Text(
                    text = record.headers.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                    fontFamily = JetBrainsMono,
                    fontSize = 9.sp,
                    color = ArtyMuted
                )
            }
            if (record.requestBody.isNotBlank()) {
                Text("REQ BODY:", style = MaterialTheme.typography.labelSmall, color = ArtyWarn)
                Text(
                    text = record.requestBody,
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = ArtyText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtyBg)
                        .border(1.dp, ArtyHairline)
                        .padding(6.dp)
                )
            }
            if (record.responseBody.isNotBlank()) {
                Text("RES BODY:", style = MaterialTheme.typography.labelSmall, color = statusColor)
                Text(
                    text = record.responseBody.take(1500),
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = ArtyText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArtyBg)
                        .border(1.dp, ArtyHairline)
                        .padding(6.dp)
                )
            }
        }
    }
}
