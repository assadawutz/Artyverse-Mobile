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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.TestCaseResult
import com.example.engine.TestStatus
import com.example.engine.TestSuiteCategory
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
fun TestsPanel(
    state: StudioUiState,
    onRunAll: () -> Unit,
    onSetFilter: (TestSuiteCategory) -> Unit,
    onToggleAutoRun: () -> Unit,
    onCreateSpec: () -> Unit,
    onGenerateAiTests: () -> Unit,
    onFixFailureWithAi: (message: String, trace: String, sourceFile: String) -> Unit,
    onJumpToFile: (String) -> Unit,
    modifier: Modifier = Modifier,
    onToggleAutoFixLoop: () -> Unit = {}
) {
    val summary = state.testSummary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ArtyBg)
    ) {
        SectionHeader(
            eyebrow = if (state.isRunningJsTests) "JS RUNTIME EXECUTING..." else "KOTLIN + HEADLESS JS RUNNER",
            title = if (summary.totalCount == 0) "READY TO RUN" else "${summary.passedCount}/${summary.totalCount} PASSING",
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.isRunningTests || state.isRunningJsTests) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = if (state.isRunningJsTests) ArtyCyan else ArtyLime,
                            strokeWidth = 2.dp
                        )
                    }
                    SwissActionButton(
                        label = "RUN ALL",
                        icon = Icons.Filled.PlayArrow,
                        accent = ArtyLime,
                        filled = true,
                        enabled = !state.isRunningTests,
                        onClick = onRunAll,
                        testTag = "run_all_tests_button"
                    )
                }
            }
        )

        // KPI Telemetry Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricCell("PASSED", "${summary.passedCount}", ArtySuccess, Modifier.weight(1f))
            MetricCell("FAILED", "${summary.failedCount}", if (summary.failedCount > 0) ArtyError else ArtyMuted, Modifier.weight(1f))
            MetricCell("DURATION", "${summary.totalDurationMs}ms", ArtyCyan, Modifier.weight(1f))
        }

        // Sharp 0px Pass/Fail Progress Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(6.dp)
                .background(ArtySurfaceAlt)
                .border(1.dp, ArtyHairline)
        ) {
            if (summary.totalCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(summary.passRate.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(if (summary.failedCount == 0) ArtyLime else ArtyError)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Filter & Actions Row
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TestSuiteCategory.entries.forEach { cat ->
                    val active = state.testFilter == cat
                    Surface(
                        color = if (active) ArtySurfaceAlt else ArtyBg,
                        border = BorderStroke(1.dp, if (active) ArtyCyan else ArtyHairline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("test_filter_${cat.name}")
                            .clickable { onSetFilter(cat) }
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) ArtyCyan else ArtyMuted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WATCH", style = MaterialTheme.typography.labelSmall, color = ArtyMuted)
                Spacer(Modifier.width(4.dp))
                Switch(
                    checked = state.autoRunTestsOnPatch,
                    onCheckedChange = { onToggleAutoRun() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ArtyBg,
                        checkedTrackColor = ArtyLime,
                        uncheckedThumbColor = ArtyMuted,
                        uncheckedTrackColor = ArtyBg
                    ),
                    modifier = Modifier.testTag("watch_tests_switch")
                )
            }
        }

        // Spec creation, AI Test Generator & Auto-Fix Loop toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SwissActionButton(
                label = "NEW SPEC",
                icon = Icons.Filled.Add,
                accent = ArtyCyan,
                onClick = onCreateSpec,
                testTag = "create_spec_button"
            )
            SwissActionButton(
                label = "AI GEN SUITE",
                icon = Icons.Filled.AutoAwesome,
                accent = ArtyLime,
                onClick = onGenerateAiTests,
                testTag = "ai_gen_tests_button"
            )
            SwissActionButton(
                label = if (state.autoFixLoopEnabled) "AUTO-FIX: ON (${state.autoFixAttempts}/${state.maxAutoFixAttempts})" else "AUTO-FIX: OFF",
                icon = Icons.Filled.AutoFixHigh,
                accent = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted,
                filled = state.autoFixLoopEnabled,
                onClick = onToggleAutoFixLoop,
                testTag = "tests_autofix_toggle"
            )
        }

        // Test Results List
        if (summary.results.isEmpty()) {
            EmptyPanelHint(
                icon = Icons.Filled.Science,
                title = "No Spec Results",
                subtitle = if (state.testFilter == TestSuiteCategory.CUSTOM) {
                    "Tap NEW SPEC to create app.spec.ts or AI GEN SUITE to generate tests."
                } else {
                    "Tap RUN ALL to execute React component & NestJS controller checks."
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(summary.results, key = { it.id }) { res ->
                    TestResultCard(
                        result = res,
                        onOpenSource = { onJumpToFile(res.sourceFile) },
                        onFix = {
                            onFixFailureWithAi(
                                "TEST FAILED [${res.suiteName}] ${res.name}: ${res.assertionDetail}",
                                res.failureTrace,
                                res.sourceFile
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TestResultCard(
    result: TestCaseResult,
    onOpenSource: () -> Unit,
    onFix: () -> Unit
) {
    val color = when (result.status) {
        TestStatus.PASS -> ArtySuccess
        TestStatus.FAIL -> ArtyError
        TestStatus.SKIP -> ArtyWarn
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ArtySurface)
            .border(1.dp, color.copy(alpha = 0.65f))
            .clickable { onOpenSource() }
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (result.status == TestStatus.FAIL) Icons.Filled.Error else Icons.Filled.CheckCircle,
                    contentDescription = result.status.name,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                StatusTag(result.category.label, if (result.category == TestSuiteCategory.NESTJS) ArtyWarn else ArtyCyan)
                if (result.isJsRuntime) {
                    Spacer(Modifier.width(4.dp))
                    StatusTag("JS DOM", ArtyLime)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = result.sourceFile,
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = ArtyMuted,
                    maxLines = 1
                )
            }
            Text(
                text = "${result.durationMs}ms",
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                color = ArtyMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = result.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = ArtyText
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = result.assertionDetail,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            color = if (result.status == TestStatus.FAIL) ArtyError else ArtyMuted
        )
        if (result.status == TestStatus.FAIL) {
            Spacer(Modifier.height(8.dp))
            SwissActionButton(
                label = "FIX WITH AI",
                icon = Icons.Filled.Build,
                accent = ArtyError,
                filled = true,
                onClick = onFix,
                testTag = "fix_test_${result.id}"
            )
        }
    }
}
