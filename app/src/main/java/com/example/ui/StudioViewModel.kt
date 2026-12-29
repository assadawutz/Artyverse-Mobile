package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiGateway
import com.example.ai.PatchParser
import com.example.data.AiProviderMode
import com.example.data.ArtyverseSeed
import com.example.data.ChatMessageEntity
import com.example.data.CodePatch
import com.example.data.ConsoleEntry
import com.example.data.ConsoleLevel
import com.example.data.DEFAULT_PROJECT_ID
import com.example.data.DeviceViewport
import com.example.data.ExportManager
import com.example.data.GitDiffItem
import com.example.data.NetworkRequestRecord
import com.example.data.PatchStatus
import com.example.data.ProjectEntity
import com.example.data.SecretConfig
import com.example.data.SecretCrypto
import com.example.data.SnapshotEntity
import com.example.data.StudioBackdropMode
import com.example.data.StudioFileEntity
import com.example.data.StudioOverlay
import com.example.data.StudioRepository
import com.example.data.StudioTab
import com.example.data.ToastMessage
import com.example.engine.CodeMetricsEngine
import com.example.engine.CollabEngine
import com.example.engine.CollabState
import com.example.engine.GitHubSyncClient
import com.example.engine.HeadlessJsTestRunner
import com.example.engine.NestJsEngine
import com.example.engine.ParsedRoute
import com.example.engine.SandboxBuilder
import com.example.engine.SandboxCacheStatus
import com.example.engine.SandboxRuntimeCache
import com.example.engine.SimulatedHttpResponse
import com.example.engine.StudioHealthReport
import com.example.engine.StudioSnippet
import com.example.engine.TestRunSummary
import com.example.engine.TestRunnerEngine
import com.example.engine.TestStatus
import com.example.engine.TestSuiteCategory
import com.example.service.FloatingAiOverlayService
import com.example.ui.state.AiPersona
import com.example.ui.state.AuraPreset
import com.example.ui.state.FloatingAiServiceController
import com.example.ui.state.FloatingAiServiceState
import com.example.ui.state.FloatingDockTab
import com.example.ui.state.SnapEdge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

private const val TAG = "StudioViewModel"

data class StudioUiState(
    val projects: List<ProjectEntity> = listOf(ArtyverseSeed.defaultProject),
    val project: ProjectEntity = ArtyverseSeed.defaultProject,
    val files: List<StudioFileEntity> = ArtyverseSeed.initialFiles,
    val messages: List<ChatMessageEntity> = ArtyverseSeed.initialMessages,
    val snapshots: List<SnapshotEntity> = emptyList(),
    val mockDb: Map<String, String> = ArtyverseSeed.initialMockDb,
    val usingDbFallback: Boolean = false,

    val activeTab: StudioTab = StudioTab.CHAT,
    val desktopLeftMode: StudioTab = StudioTab.CHAT, // CHAT | TESTS | GIT
    val desktopRightMode: StudioTab = StudioTab.PREVIEW, // PREVIEW | INSPECT
    val activeFilePath: String = "App.tsx",
    val editorDraft: String = "",
    val isEditorDirty: Boolean = false,

    // AI streaming & Auto-Fix Loop
    val aiProviderMode: AiProviderMode = AiProviderMode.FIREBASE_GEMINI,
    val selectedModel: String = "gemini-4-hydrogen",
    val isStreaming: Boolean = false,
    val streamingBuffer: String = "",
    val lastUserPrompt: String = "",
    val aiError: String? = null,
    val autoFixLoopEnabled: Boolean = false,
    val autoFixAttempts: Int = 0,
    val maxAutoFixAttempts: Int = 2,

    // Sandbox, Offline Runtime Cache & Console
    val sandboxHtml: String = "",
    val sandboxVersion: Long = 1L,
    val viewport: DeviceViewport = DeviceViewport.DESKTOP,
    val landscapeFlip: Boolean = false,
    val offlineCacheEnabled: Boolean = true,
    val cacheStatus: SandboxCacheStatus = SandboxCacheStatus(),
    val showPipPeek: Boolean = false,
    val consoleEntries: List<ConsoleEntry> = emptyList(),
    val consoleFilter: String = "ALL", // ALL | LOG | WARN | ERR
    val barePackages: List<String> = emptyList(),

    // NestJS Inspector & Network Recorder
    val parsedRoutes: List<ParsedRoute> = emptyList(),
    val selectedRouteId: String? = null,
    val inspectSubTab: String = "TESTER", // TESTER | NETWORK | MOCK_DB
    val inspectAuthEnabled: Boolean = false,
    val inspectBearerToken: String = "arty_dev_jwt_token_9x",
    val inspectPayload: String = """{"name": "QA Lead", "email": "qa@artyverse.studio", "role": "developer"}""",
    val inspectResponse: SimulatedHttpResponse? = null,
    val networkRequests: List<NetworkRequestRecord> = emptyList(),

    // Automated Testing Suite (+ Headless WebView JS Runner)
    val testSummary: TestRunSummary = TestRunSummary(),
    val testFilter: TestSuiteCategory = TestSuiteCategory.ALL,
    val isRunningTests: Boolean = false,
    val isRunningJsTests: Boolean = false,
    val autoRunTestsOnPatch: Boolean = true,
    val jsTestRunToken: Long = 0L,
    val jsTestHarnessHtml: String = "",

    // GitHub Sync
    val gitOwner: String = "",
    val gitRepo: String = "",
    val gitBranch: String = "main",
    val gitCommitMessage: String = "feat: update ARTYVERSE workspace",
    val gitDiffs: List<GitDiffItem> = emptyList(),
    val gitBusy: Boolean = false,
    val gitError: String? = null,
    val gitStatusBanner: String? = null,
    val lastCommitSha: String? = null,
    val showMainBranchWarning: Boolean = false,

    // Isolated Secrets (AES-256-GCM encrypted at rest; exposed only to Settings modal fields)
    val secretConfig: SecretConfig = SecretConfig(),
    val secretSecurityBadge: String = "AES-256 KEYSTORE",

    // Modern Visual Theme & Advanced Studio Tools
    val backdropMode: StudioBackdropMode = StudioBackdropMode.AURORA_GLASS,
    val floatingAiExpanded: Boolean = false,
    val healthReport: StudioHealthReport = CodeMetricsEngine.analyzeWorkspace(ArtyverseSeed.initialFiles),
    val globalSearchQuery: String = "",
    val globalSearchHits: List<CodeMetricsEngine.GlobalSearchHit> = emptyList(),

    // Overlays & Toasts
    val overlay: StudioOverlay = StudioOverlay.NONE,
    val diffPatchTarget: CodePatch? = null,
    val toast: ToastMessage? = null
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StudioRepository(application)
    private val aiGateway = AiGateway()
    private val gitClient = GitHubSyncClient()
    val sandboxRuntimeCache = SandboxRuntimeCache(application)

    val collabEngine = CollabEngine(
        scope = viewModelScope,
        onRemoteFileUpdate = { path, content, crdtVersion, peerName ->
            viewModelScope.launch {
                applyRemoteCrdtFile(path, content, crdtVersion, peerName)
            }
        }
    )

    val collabState: StateFlow<CollabState> = collabEngine.state

    private val prefs = application.getSharedPreferences("artyverse_fallback_v4", android.content.Context.MODE_PRIVATE)
    val floatingAiService = FloatingAiServiceController(prefs)
    val floatingAiState: StateFlow<FloatingAiServiceState> = floatingAiService.state

    private val _uiState = MutableStateFlow(
        StudioUiState(
            secretSecurityBadge = SecretCrypto.getSecurityBadge(),
            backdropMode = runCatching {
                StudioBackdropMode.valueOf(prefs.getString("backdrop_mode", StudioBackdropMode.AURORA_GLASS.name) ?: StudioBackdropMode.AURORA_GLASS.name)
            }.getOrDefault(StudioBackdropMode.AURORA_GLASS)
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var sandboxDebounceJob: Job? = null
    private var jsTestTimeoutJob: Job? = null
    private var toastJob: Job? = null
    private var pendingAutoFixCheck: Boolean = false

    init {
        viewModelScope.launch {
            repository.initializeOrRecover()
            val secrets = repository.loadSecretConfig()
            _uiState.update {
                it.copy(
                    secretConfig = secrets,
                    secretSecurityBadge = SecretCrypto.getSecurityBadge()
                )
            }
            collabEngine.configureIdentity(secrets.collabDisplayName, "artyverse-main")
            // Silently pre-cache core runtime scripts if online and not cached yet
            if (_uiState.value.offlineCacheEnabled && !sandboxRuntimeCache.status.value.isFullyCached) {
                sandboxRuntimeCache.prefetchAll(forceRefresh = false)
            }
        }

        // Observe offline CDN cache status
        viewModelScope.launch {
            sandboxRuntimeCache.status.collect { cache ->
                _uiState.update { it.copy(cacheStatus = cache) }
            }
        }

        // Observe list of all projects for workspace switcher
        viewModelScope.launch {
            repository.allProjectsFlow.collect { list ->
                _uiState.update {
                    it.copy(projects = list.ifEmpty { listOf(ArtyverseSeed.defaultProject) })
                }
            }
        }

        // Observe Room database flows (scoped dynamically to activeProjectId)
        viewModelScope.launch {
            combine(
                repository.projectFlow,
                repository.filesFlow,
                repository.messagesFlow,
                repository.mockDbFlow,
                repository.snapshotsFlow
            ) { project, files, messages, mockList, snapshots ->
                Tuple5(project, files, messages, mockList, snapshots)
            }.collect { (project, files, messages, mockList, snapshots) ->
                val safeFiles = if (files.isNotEmpty()) files else ArtyverseSeed.initialFiles
                val dbMap = mockList.associate { it.collectionKey to it.recordsJson }
                    .ifEmpty { ArtyverseSeed.initialMockDb }
                val routes = NestJsEngine.parseRoutes(safeFiles)
                val (diffs, _) = gitClient.computeLocalDiff(safeFiles)
                val barePkgs = SandboxBuilder.extractBarePackages(safeFiles)
                val report = CodeMetricsEngine.analyzeWorkspace(safeFiles)

                val current = _uiState.value
                val searchHits = if (current.globalSearchQuery.isNotBlank()) {
                    CodeMetricsEngine.searchAcrossFiles(safeFiles, current.globalSearchQuery)
                } else {
                    emptyList()
                }
                val activePath = safeFiles.firstOrNull { it.path == current.activeFilePath }?.path
                    ?: safeFiles.firstOrNull { it.path == "App.tsx" }?.path
                    ?: safeFiles.firstOrNull()?.path
                    ?: "App.tsx"
                val activeContent = safeFiles.firstOrNull { it.path == activePath }?.content.orEmpty()
                val nextDraft = if (current.isEditorDirty && activePath == current.activeFilePath) {
                    current.editorDraft
                } else {
                    activeContent
                }
                val selectedRoute = routes.firstOrNull { it.id == current.selectedRouteId }?.id
                    ?: routes.firstOrNull()?.id

                val nextProject = project ?: ArtyverseSeed.defaultProject
                val projectSwitched = nextProject.id != current.project.id

                _uiState.value = current.copy(
                    project = nextProject,
                    files = safeFiles,
                    messages = messages.ifEmpty { ArtyverseSeed.initialMessages },
                    mockDb = dbMap,
                    snapshots = snapshots,
                    activeFilePath = activePath,
                    editorDraft = nextDraft,
                    isEditorDirty = if (projectSwitched) false else current.isEditorDirty,
                    parsedRoutes = routes,
                    selectedRouteId = selectedRoute,
                    gitDiffs = diffs,
                    barePackages = barePkgs,
                    healthReport = report,
                    globalSearchHits = searchHits,
                    networkRequests = if (projectSwitched) emptyList() else current.networkRequests,
                    consoleEntries = if (projectSwitched) emptyList() else current.consoleEntries,
                    gitOwner = if (projectSwitched) nextProject.githubOwner else current.gitOwner.ifBlank { nextProject.githubOwner },
                    gitRepo = if (projectSwitched) nextProject.githubRepo else current.gitRepo.ifBlank { nextProject.githubRepo },
                    gitBranch = if (projectSwitched) nextProject.githubBranch.ifBlank { "main" } else current.gitBranch.ifBlank { nextProject.githubBranch.ifBlank { "main" } }
                )

                scheduleSandboxRebuild(safeFiles, dbMap, immediate = current.sandboxHtml.isBlank() || projectSwitched)
            }
        }

        viewModelScope.launch {
            repository.usingFallback.collect { fallback ->
                _uiState.update { it.copy(usingDbFallback = fallback) }
            }
        }

        // Run initial Automated Testing Suite quietly on launch
        viewModelScope.launch {
            delay(350L)
            runAutomatedTests(showToastOnFinish = false)
        }
    }

    // Multi-Project Workspace Switcher
    fun switchProject(projectId: String) {
        viewModelScope.launch {
            repository.switchProject(projectId)
            _uiState.value = _uiState.value.copy(
                overlay = StudioOverlay.NONE,
                isEditorDirty = false,
                autoFixAttempts = 0
            )
            val targetName = _uiState.value.projects.firstOrNull { it.id == projectId }?.name ?: "WORKSPACE"
            showToast("SWITCHED → $targetName")
            delay(250L)
            runAutomatedTests(showToastOnFinish = false)
        }
    }

    fun createProject(name: String, cloneFromCurrent: Boolean = false) {
        viewModelScope.launch {
            val created = repository.createProject(name, cloneFromCurrent = cloneFromCurrent)
            _uiState.value = _uiState.value.copy(
                overlay = StudioOverlay.NONE,
                isEditorDirty = false,
                autoFixAttempts = 0
            )
            showToast(if (cloneFromCurrent) "CLONED → ${created.name}" else "CREATED → ${created.name}")
            delay(250L)
            runAutomatedTests(showToastOnFinish = false)
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newName)
            showToast("RENAMED WORKSPACE")
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            val ok = repository.deleteProject(projectId)
            if (ok) showToast("WORKSPACE DELETED")
            else showToast("Cannot delete last workspace", isError = true)
        }
    }

    // Navigation & Overlays
    fun selectTab(tab: StudioTab) {
        val st = _uiState.value
        val nextLeft = if (tab == StudioTab.CHAT || tab == StudioTab.TESTS || tab == StudioTab.GIT) tab else st.desktopLeftMode
        val nextRight = if (tab == StudioTab.PREVIEW || tab == StudioTab.INSPECT) tab else st.desktopRightMode
        _uiState.value = st.copy(
            activeTab = tab,
            desktopLeftMode = nextLeft,
            desktopRightMode = nextRight
        )
    }

    fun selectDesktopLeftMode(tab: StudioTab) {
        _uiState.value = _uiState.value.copy(desktopLeftMode = tab)
    }

    fun selectDesktopRightMode(tab: StudioTab) {
        _uiState.value = _uiState.value.copy(desktopRightMode = tab)
    }

    fun setInspectSubTab(subTab: String) {
        _uiState.value = _uiState.value.copy(inspectSubTab = subTab)
    }

    fun openNetworkRecorder() {
        _uiState.value = _uiState.value.copy(
            inspectSubTab = "NETWORK",
            activeTab = StudioTab.INSPECT,
            desktopRightMode = StudioTab.INSPECT
        )
    }

    fun setOverlay(overlay: StudioOverlay) {
        _uiState.value = _uiState.value.copy(overlay = overlay)
    }

    fun openDiffViewer(patch: CodePatch) {
        _uiState.value = _uiState.value.copy(diffPatchTarget = patch, overlay = StudioOverlay.DIFF_VIEW)
    }

    fun togglePipPeek() {
        _uiState.value = _uiState.value.copy(showPipPeek = !_uiState.value.showPipPeek)
    }

    // Aurora Backdrop Mode, Floating AI Assistant, Global Search & Snippets
    fun setBackdropMode(mode: StudioBackdropMode) {
        prefs.edit().putString("backdrop_mode", mode.name).apply()
        _uiState.value = _uiState.value.copy(backdropMode = mode)
        showToast("THEME → ${mode.label}")
    }

    fun cycleBackdropMode() {
        val values = StudioBackdropMode.entries
        val nextIdx = (values.indexOf(_uiState.value.backdropMode) + 1) % values.size
        setBackdropMode(values[nextIdx])
    }

    fun toggleFloatingAi() {
        floatingAiService.toggleExpanded()
        _uiState.update { it.copy(floatingAiExpanded = floatingAiService.state.value.isExpanded) }
    }

    fun setFloatingAiExpanded(expanded: Boolean) {
        floatingAiService.setExpanded(expanded)
        _uiState.update { it.copy(floatingAiExpanded = expanded) }
    }

    fun setFloatingAiEnabled(enabled: Boolean) {
        floatingAiService.setServiceEnabled(enabled)
        _uiState.update { it.copy(floatingAiExpanded = floatingAiService.state.value.isExpanded) }
        showToast(if (enabled) "ASTRA SERVICE ONLINE" else "ASTRA SERVICE PAUSED")
    }

    fun toggleFloatingAiEdgeDock() {
        val nextDocked = !floatingAiService.state.value.isEdgeDocked
        floatingAiService.setEdgeDocked(nextDocked)
        _uiState.update { it.copy(floatingAiExpanded = floatingAiService.state.value.isExpanded) }
        showToast(if (nextDocked) "DOCKED TO ${floatingAiService.state.value.snappedEdge.label} EDGE" else "ASTRA ORB RESTORED")
    }

    fun setFloatingAiAura(preset: AuraPreset) {
        floatingAiService.setAuraPreset(preset)
        FloatingAiOverlayService.refreshTheme(getApplication())
        showToast("AURA → ${preset.label}")
    }

    fun cycleFloatingAiAura() {
        val next = floatingAiService.cycleAuraPreset()
        FloatingAiOverlayService.refreshTheme(getApplication())
        showToast("AURA → ${next.label}")
    }

    fun setFloatingAiPersona(persona: AiPersona) {
        floatingAiService.setPersona(persona)
        FloatingAiOverlayService.refreshTheme(getApplication())
        showToast("MODE → ${persona.label}")
    }

    fun setFloatingAiDockTab(tab: FloatingDockTab) {
        floatingAiService.setDockTab(tab)
    }

    fun setFloatingAiSnapEdge(edge: SnapEdge) {
        floatingAiService.setSnappedEdge(edge)
        showToast("SNAPPED → ${edge.label}")
    }

    fun sendPromptWithPersona(rawPrompt: String, persona: AiPersona = floatingAiService.state.value.activePersona) {
        val clean = rawPrompt.trim()
        if (clean.isBlank()) return
        floatingAiService.setPersona(persona)
        sendPrompt(clean)
    }

    fun updateGlobalSearch(query: String) {
        val hits = CodeMetricsEngine.searchAcrossFiles(_uiState.value.files, query)
        _uiState.value = _uiState.value.copy(
            globalSearchQuery = query,
            globalSearchHits = hits
        )
    }

    fun jumpToSearchHit(filePath: String) {
        selectFile(filePath)
        _uiState.value = _uiState.value.copy(overlay = StudioOverlay.NONE)
        selectTab(StudioTab.CODE)
    }

    fun insertSnippet(snippet: StudioSnippet) {
        val cleanSlug = snippet.id.replace("_", "-")
        val targetPath = when (snippet.targetExtension) {
            ".controller.ts" -> "$cleanSlug.controller.ts"
            ".dto.ts" -> "$cleanSlug.dto.ts"
            ".spec.ts" -> "app.spec.ts"
            ".tsx" -> snippet.title.replace(Regex("""[^A-Za-z0-9]"""), "").ifBlank { "Snippet" } + ".tsx"
            else -> "$cleanSlug.ts"
        }
        val existing = _uiState.value.files.firstOrNull { it.path.equals(targetPath, true) }
        if (existing != null) {
            val merged = existing.content.trimEnd() + "\n\n// --- ${snippet.title} ---\n" + snippet.code + "\n"
            viewModelScope.launch {
                repository.upsertFile(existing.copy(content = merged, updatedBy = "snippet"))
                _uiState.value = _uiState.value.copy(
                    activeFilePath = existing.path,
                    editorDraft = merged,
                    isEditorDirty = false,
                    overlay = StudioOverlay.NONE
                )
                selectTab(StudioTab.CODE)
                showToast("INSERTED INTO ${existing.path}")
            }
        } else {
            createFile(targetPath, snippet.code)
            selectTab(StudioTab.CODE)
        }
    }

    fun fixLatestIssueWithAssistant() {
        val st = _uiState.value
        val latestErr = st.consoleEntries.firstOrNull { it.level == ConsoleLevel.ERR }
        val latestFail = st.testSummary.results.firstOrNull { it.status == TestStatus.FAIL }
        val healthIssue = st.healthReport.issues.firstOrNull()
        val prompt = when {
            latestErr != null -> "FIX THIS CONSOLE ERROR in ${latestErr.sourceFile.ifBlank { st.activeFilePath }}:\n${latestErr.message}\n${latestErr.detail.take(600)}\nReturn complete patched file using ```tsx file=... or ```ts file=..."
            latestFail != null -> "FIX THIS FAILING TEST in ${latestFail.sourceFile}:\n${latestFail.name}: ${latestFail.assertionDetail}\n${latestFail.failureTrace.take(500)}\nReturn complete patched file."
            healthIssue != null -> "RESOLVE THIS CODE HEALTH ISSUE in ${healthIssue.filePath}:\n${healthIssue.title} — ${healthIssue.detail}\nReturn complete patched file using ```tsx file=${healthIssue.filePath} or ```ts file=${healthIssue.filePath}."
            else -> "Audit ${st.activeFilePath} for edge-case bugs, strict TypeScript safety, and modern visual polish."
        }
        sendPrompt(prompt)
    }

    // Virtual FS & Code Editor
    fun selectFile(path: String) {
        val content = _uiState.value.files.firstOrNull { it.path == path }?.content.orEmpty()
        _uiState.value = _uiState.value.copy(
            activeFilePath = path,
            editorDraft = content,
            isEditorDirty = false
        )
        collabEngine.broadcastCursor(path, 1, 1, false)
    }

    fun onEditorTextChanged(text: String) {
        _uiState.value = _uiState.value.copy(editorDraft = text, isEditorDirty = true)
        val line = text.lines().size.coerceAtLeast(1)
        collabEngine.broadcastCursor(_uiState.value.activeFilePath, line, text.substringAfterLast('\n').length, true)
    }

    fun saveActiveFile() {
        val st = _uiState.value
        val existing = st.files.firstOrNull { it.path == st.activeFilePath } ?: return
        val crdtVer = collabEngine.broadcastFileEdit(existing.path, st.editorDraft)
        viewModelScope.launch {
            repository.upsertFile(
                existing.copy(
                    content = st.editorDraft,
                    crdtVersion = crdtVer,
                    updatedBy = st.secretConfig.collabDisplayName
                )
            )
            _uiState.value = _uiState.value.copy(isEditorDirty = false)
            showToast("SAVED ${existing.path} (L:$crdtVer)")
            if (_uiState.value.autoRunTestsOnPatch) {
                runAutomatedTests(showToastOnFinish = false)
            }
        }
    }

    fun createFile(rawPath: String, templateContent: String = "") {
        val path = rawPath.trim().removePrefix("/")
        if (path.isBlank()) {
            showToast("Enter a valid file path", isError = true)
            return
        }
        if (_uiState.value.files.any { it.path.equals(path, true) }) {
            showToast("File $path already exists", isError = true)
            return
        }
        val starter = templateContent.ifBlank {
            when {
                path.contains(".spec.", true) || path.contains(".test.", true) -> TestRunnerEngine.defaultSpecTemplate()
                path.endsWith(".tsx", true) -> "import React from 'react';\n\nexport default function Component() {\n  return (\n    <div className=\"p-4 border border-[#22242C] text-[#F5F5F5]\">\n      $path\n    </div>\n  );\n}"
                path.endsWith(".controller.ts", true) -> "import { Controller, Get } from '@nestjs/common';\n\n@Controller('api/${path.substringBefore('.')}')\nexport class CustomController {\n  @Get() findAll() { return []; }\n}"
                else -> "// $path\n"
            }
        }
        val file = StudioFileEntity(
            id = "file_${UUID.randomUUID().toString().take(8)}",
            path = path,
            language = StudioRepository.inferLanguage(path),
            category = StudioRepository.inferCategory(path),
            content = starter
        )
        viewModelScope.launch {
            repository.upsertFile(file)
            _uiState.value = _uiState.value.copy(
                activeFilePath = path,
                editorDraft = starter,
                isEditorDirty = false,
                overlay = StudioOverlay.NONE
            )
            collabEngine.broadcastFileEdit(path, starter)
            showToast("CREATED $path")
        }
    }

    fun deleteFile(file: StudioFileEntity) {
        if (_uiState.value.files.size <= 1) {
            showToast("Cannot delete last workspace file", isError = true)
            return
        }
        viewModelScope.launch {
            repository.createSnapshot("Before delete ${file.path}", _uiState.value.files)
            repository.deleteFile(file.id)
            showToast("DELETED ${file.path}")
        }
    }

    private suspend fun applyRemoteCrdtFile(path: String, content: String, crdtVersion: Long, peerName: String) {
        val existing = _uiState.value.files.firstOrNull { it.path == path }
        val updated = existing?.copy(content = content, crdtVersion = crdtVersion, updatedBy = peerName)
            ?: StudioFileEntity(
                id = "file_${UUID.randomUUID().toString().take(8)}",
                path = path,
                language = StudioRepository.inferLanguage(path),
                category = StudioRepository.inferCategory(path),
                content = content,
                crdtVersion = crdtVersion,
                updatedBy = peerName
            )
        repository.upsertFile(updated)
        if (_uiState.value.activeFilePath == path && !_uiState.value.isEditorDirty) {
            _uiState.value = _uiState.value.copy(editorDraft = content)
        }
        showToast("CRDT sync from $peerName → $path")
    }

    // AI Chat & Streaming Auto-Patch
    fun setAiProvider(mode: AiProviderMode) {
        _uiState.value = _uiState.value.copy(aiProviderMode = mode, aiError = null)
    }

    fun setSelectedModel(model: String) {
        _uiState.value = _uiState.value.copy(selectedModel = model)
        viewModelScope.launch {
            repository.updateProject(_uiState.value.project.copy(activeModel = model))
        }
    }

    fun sendPrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _uiState.value.isStreaming) return

        val activePersona = floatingAiService.state.value.activePersona
        val requestStartedMs = System.currentTimeMillis()
        floatingAiService.recordPrompt(prompt)

        val userMsg = ChatMessageEntity(
            id = "msg_u_${UUID.randomUUID().toString().take(8)}",
            role = "user",
            content = prompt
        )
        _uiState.update {
            it.copy(
                isStreaming = true,
                streamingBuffer = "",
                lastUserPrompt = prompt,
                aiError = null
            )
        }

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            repository.upsertMessage(userMsg)
            try {
                val st = _uiState.value
                val personaWrappedPrompt = activePersona.wrapPrompt(prompt)
                val (fullText, usedModel) = aiGateway.streamResponse(
                    providerMode = st.aiProviderMode,
                    selectedModel = st.selectedModel,
                    secretConfig = st.secretConfig,
                    userPrompt = personaWrappedPrompt,
                    files = st.files,
                    activeFilePath = st.activeFilePath,
                    onChunk = { partial ->
                        _uiState.update { it.copy(streamingBuffer = partial) }
                    }
                )
                val latencyMs = (System.currentTimeMillis() - requestStartedMs).coerceAtLeast(1L)
                floatingAiService.recordCompletion(latencyMs, fullText.length)
                val patches = PatchParser.extractPatches(fullText, _uiState.value.files)
                val assistantMsg = ChatMessageEntity(
                    id = "msg_a_${UUID.randomUUID().toString().take(8)}",
                    role = "assistant",
                    content = fullText,
                    modelTag = "${usedModel.uppercase()} · ${activePersona.shortCode}",
                    patchesJson = PatchParser.patchesToJson(patches)
                )
                repository.upsertMessage(assistantMsg)
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        streamingBuffer = "",
                        aiError = null
                    )
                }
                if (patches.isNotEmpty()) {
                    showToast("${patches.size} PATCH CARD(S) READY")
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isStreaming = false, streamingBuffer = "") }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                val msg = e.localizedMessage ?: "AI request failed."
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        streamingBuffer = "",
                        aiError = msg
                    )
                }
                repository.upsertMessage(
                    ChatMessageEntity(
                        id = "msg_e_${UUID.randomUUID().toString().take(8)}",
                        role = "assistant",
                        modelTag = "ERROR",
                        content = msg,
                        isError = true
                    )
                )
            }
        }
    }

    fun cancelStreaming() {
        streamJob?.cancel()
        streamJob = null
        pendingAutoFixCheck = false
        _uiState.value = _uiState.value.copy(
            isStreaming = false,
            streamingBuffer = "",
            autoFixAttempts = 0
        )
        showToast("STREAM CANCELLED")
    }

    fun toggleAutoFixLoop() {
        val next = !_uiState.value.autoFixLoopEnabled
        _uiState.value = _uiState.value.copy(
            autoFixLoopEnabled = next,
            autoFixAttempts = 0
        )
        showToast(if (next) "AUTO-FIX LOOP: ON (MAX 2)" else "AUTO-FIX LOOP: OFF")
    }

    fun stopAutoFixLoop() {
        pendingAutoFixCheck = false
        cancelStreaming()
        _uiState.value = _uiState.value.copy(autoFixLoopEnabled = false, autoFixAttempts = 0)
    }

    fun retryLastPrompt() {
        val last = _uiState.value.lastUserPrompt
        if (last.isNotBlank()) sendPrompt(last)
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearMessages()
            showToast("CHAT CLEARED")
        }
    }

    fun applyPatch(messageId: String, patch: CodePatch) {
        viewModelScope.launch {
            val st = _uiState.value
            val snap = repository.createSnapshot("Pre-patch ${patch.filePath}", st.files)
            val existing = st.files.firstOrNull { it.path.equals(patch.filePath, true) }
            val ver = collabEngine.broadcastFileEdit(patch.filePath, patch.newContent)
            val updatedFile = existing?.copy(
                content = patch.newContent,
                crdtVersion = ver,
                updatedBy = "ai-patch"
            ) ?: StudioFileEntity(
                id = "file_${UUID.randomUUID().toString().take(8)}",
                path = patch.filePath,
                language = patch.language.ifBlank { StudioRepository.inferLanguage(patch.filePath) },
                category = StudioRepository.inferCategory(patch.filePath),
                content = patch.newContent,
                crdtVersion = ver,
                updatedBy = "ai-patch"
            )
            repository.upsertFile(updatedFile)
            updatePatchStatusInMessage(messageId, patch.id, PatchStatus.APPLIED, snap.id)
            _uiState.value = _uiState.value.copy(
                activeFilePath = updatedFile.path,
                editorDraft = updatedFile.content,
                isEditorDirty = false
            )
            showToast("APPLIED ${patch.filePath} · SNAPSHOT SAVED")
            if (_uiState.value.autoRunTestsOnPatch || _uiState.value.autoFixLoopEnabled) {
                pendingAutoFixCheck = _uiState.value.autoFixLoopEnabled
                delay(150L)
                runAutomatedTests(showToastOnFinish = false)
            }
        }
    }

    fun revertPatch(messageId: String, patch: CodePatch) {
        viewModelScope.launch {
            val snapId = patch.snapshotId
            if (snapId != null) {
                repository.restoreSnapshot(snapId)
            } else if (patch.oldContent != null) {
                val existing = _uiState.value.files.firstOrNull { it.path.equals(patch.filePath, true) }
                if (existing != null) {
                    repository.upsertFile(existing.copy(content = patch.oldContent))
                }
            }
            updatePatchStatusInMessage(messageId, patch.id, PatchStatus.REVERTED, null)
            showToast("REVERTED ${patch.filePath}")
        }
    }

    fun restoreSnapshot(snapshot: SnapshotEntity) {
        viewModelScope.launch {
            val restored = repository.restoreSnapshot(snapshot.id)
            if (restored != null) {
                showToast("RESTORED: ${snapshot.label}")
            } else {
                showToast("Failed restoring snapshot", isError = true)
            }
        }
    }

    private suspend fun updatePatchStatusInMessage(
        messageId: String,
        patchId: String,
        status: PatchStatus,
        snapshotId: String?
    ) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val updatedPatches = PatchParser.patchesFromJson(msg.patchesJson).map { p ->
            if (p.id == patchId) p.copy(status = status, snapshotId = snapshotId ?: p.snapshotId) else p
        }
        repository.upsertMessage(msg.copy(patchesJson = PatchParser.patchesToJson(updatedPatches)))
    }

    // Live Sandbox & Console Bridge
    private fun scheduleSandboxRebuild(files: List<StudioFileEntity>, mockDb: Map<String, String>, immediate: Boolean = false) {
        sandboxDebounceJob?.cancel()
        sandboxDebounceJob = viewModelScope.launch {
            if (!immediate) delay(350L)
            val st = _uiState.value
            val html = SandboxBuilder.buildHtmlDocument(
                files = files,
                mockDb = mockDb,
                offlineCacheEnabled = st.offlineCacheEnabled,
                bearerToken = if (st.inspectAuthEnabled) st.inspectBearerToken else ""
            )
            _uiState.value = _uiState.value.copy(
                sandboxHtml = html,
                sandboxVersion = _uiState.value.sandboxVersion + 1
            )
        }
    }

    fun reloadSandbox() {
        val st = _uiState.value
        scheduleSandboxRebuild(st.files, st.mockDb, immediate = true)
        showToast("SANDBOX RELOADED")
    }

    fun setViewport(vp: DeviceViewport) {
        _uiState.value = _uiState.value.copy(viewport = vp)
    }

    fun toggleLandscapeFlip() {
        _uiState.value = _uiState.value.copy(landscapeFlip = !_uiState.value.landscapeFlip)
    }

    fun toggleOfflineCache() {
        val next = !_uiState.value.offlineCacheEnabled
        _uiState.value = _uiState.value.copy(offlineCacheEnabled = next)
        if (next && !sandboxRuntimeCache.status.value.isFullyCached) {
            prefetchSandboxCache(forceRefresh = false)
        }
        reloadSandbox()
    }

    fun prefetchSandboxCache(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            showToast("PREFETCHING SANDBOX RUNTIME...")
            val status = sandboxRuntimeCache.prefetchAll(forceRefresh = forceRefresh)
            if (status.isFullyCached) {
                showToast("OFFLINE CACHE READY (${status.cachedCount}/${status.totalCount} · ${status.formattedSize})")
                reloadSandbox()
            } else {
                showToast(
                    "CACHE ${status.cachedCount}/${status.totalCount}" +
                        (status.errorMessage?.let { " · $it" } ?: ""),
                    isError = status.cachedCount == 0
                )
            }
        }
    }

    fun clearSandboxCache() {
        sandboxRuntimeCache.clearCache()
        showToast("OFFLINE RUNTIME CACHE CLEARED")
    }

    fun onWebViewBridgeMessage(rawJson: String) {
        try {
            val env = JSONObject(rawJson)
            val type = env.optString("type")
            val payload = env.optJSONObject("payload") ?: return
            when (type) {
                "console" -> {
                    val lvl = runCatching { ConsoleLevel.valueOf(payload.optString("level", "LOG")) }.getOrDefault(ConsoleLevel.LOG)
                    val entry = ConsoleEntry(
                        id = "log_${UUID.randomUUID().toString().take(8)}",
                        level = lvl,
                        message = payload.optString("message", ""),
                        detail = payload.optString("detail", ""),
                        sourceFile = payload.optString("source", "")
                    )
                    _uiState.update { current ->
                        current.copy(consoleEntries = (listOf(entry) + current.consoleEntries).take(120))
                    }
                }
                "db_sync" -> {
                    val col = payload.optString("collectionKey")
                    val json = payload.optString("recordsJson")
                    if (col.isNotBlank() && json.isNotBlank()) {
                        viewModelScope.launch { repository.saveMockCollection(col, json) }
                    }
                }
                "network" -> {
                    val headersObj = payload.optJSONObject("headers")
                    val headersMap = buildMap<String, String> {
                        headersObj?.keys()?.forEach { k -> put(k, headersObj.optString(k)) }
                    }
                    val rec = NetworkRequestRecord(
                        id = "net_${UUID.randomUUID().toString().take(8)}",
                        method = payload.optString("method", "GET"),
                        url = payload.optString("url", "/api/"),
                        status = payload.optInt("status", 200),
                        latencyMs = payload.optLong("latencyMs", 1L).coerceAtLeast(1L),
                        source = "SANDBOX",
                        requestBody = payload.optString("requestBody", ""),
                        responseBody = payload.optString("responseBody", ""),
                        headers = headersMap
                    )
                    _uiState.update { current ->
                        current.copy(networkRequests = (listOf(rec) + current.networkRequests).take(100))
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun clearNetworkRequests() {
        _uiState.value = _uiState.value.copy(networkRequests = emptyList())
        showToast("NETWORK TIMELINE CLEARED")
    }

    fun replayNetworkRequest(record: NetworkRequestRecord) {
        val st = _uiState.value
        val matchingRoute = st.parsedRoutes.firstOrNull { r ->
            r.method.equals(record.method, true) && (
                record.url.equals(r.fullPath, true) ||
                    (r.fullPath.contains(":id") && record.url.startsWith("/${r.basePath}/"))
                )
        }
        val bearer = if (st.inspectAuthEnabled) "Bearer ${st.inspectBearerToken.trim()}" else null
        val resp = NestJsEngine.execute(
            method = record.method,
            rawUrl = record.url,
            bodyText = record.requestBody.ifBlank { null },
            bearerToken = bearer,
            files = st.files,
            mockDb = st.mockDb
        )
        val replayed = NetworkRequestRecord(
            id = "net_${UUID.randomUUID().toString().take(8)}",
            method = record.method,
            url = record.url,
            status = resp.status,
            latencyMs = resp.latencyMs,
            source = "INSPECT",
            requestBody = record.requestBody,
            responseBody = resp.bodyJson.take(4000),
            headers = resp.headers
        )
        _uiState.value = st.copy(
            selectedRouteId = matchingRoute?.id ?: st.selectedRouteId,
            inspectPayload = if (record.requestBody.isNotBlank()) record.requestBody else st.inspectPayload,
            inspectResponse = resp,
            inspectSubTab = "TESTER",
            networkRequests = (listOf(replayed) + st.networkRequests).take(100)
        )
        resp.mutatedCollection?.let { (col, json) ->
            viewModelScope.launch { repository.saveMockCollection(col, json) }
        }
        showToast("REPLAYED ${record.method} ${record.url} → ${resp.status}", isError = resp.status >= 400)
    }

    fun convertNetworkToSpec(record: NetworkRequestRecord) {
        viewModelScope.launch {
            val st = _uiState.value
            val existing = st.files.firstOrNull { it.path.equals("app.spec.ts", true) }
            val updatedContent = TestRunnerEngine.appendNetworkAssertionToSpec(
                existingContent = existing?.content,
                method = record.method,
                url = record.url,
                expectedStatus = record.status
            )
            val specFile = existing?.copy(content = updatedContent, updatedBy = "net-recorder")
                ?: StudioFileEntity(
                    id = "file_${UUID.randomUUID().toString().take(8)}",
                    path = "app.spec.ts",
                    language = "typescript",
                    category = "test",
                    content = updatedContent,
                    updatedBy = "net-recorder"
                )
            repository.upsertFile(specFile)
            showToast("ADDED SPEC FOR ${record.method} ${record.url}")
            selectTab(StudioTab.TESTS)
            delay(180L)
            runAutomatedTests(showToastOnFinish = true)
        }
    }

    fun setConsoleFilter(filter: String) {
        _uiState.value = _uiState.value.copy(consoleFilter = filter)
    }

    fun clearConsole() {
        _uiState.value = _uiState.value.copy(consoleEntries = emptyList())
    }

    fun fixErrorWithAi(errorMessage: String, detail: String, sourceFile: String) {
        val prompt = buildString {
            appendLine("FIX THIS ERROR from ${sourceFile.ifBlank { _uiState.value.activeFilePath }}:")
            appendLine(errorMessage)
            if (detail.isNotBlank()) {
                appendLine("STACK / TRACE:")
                appendLine(detail.take(800))
            }
            appendLine("Return the complete patched file using a ```tsx file=... or ```ts file=... block.")
        }
        selectTab(StudioTab.CHAT)
        sendPrompt(prompt)
    }

    // NestJS Inspector
    fun selectRoute(routeId: String) {
        val route = _uiState.value.parsedRoutes.firstOrNull { it.id == routeId } ?: return
        val samplePayload = when {
            route.method == "POST" && route.basePath.contains("users") ->
                """{"name": "System Tester", "email": "tester@artyverse.studio", "role": "developer"}"""
            route.method == "PATCH" && route.basePath.contains("users") ->
                """{"status": "idle"}"""
            route.method == "POST" && route.basePath.contains("tasks") ->
                """{"title": "Ship release build", "priority": "P0", "done": false}"""
            else -> _uiState.value.inspectPayload
        }
        _uiState.value = _uiState.value.copy(
            selectedRouteId = routeId,
            inspectPayload = samplePayload
        )
    }

    fun toggleInspectAuth() {
        _uiState.value = _uiState.value.copy(inspectAuthEnabled = !_uiState.value.inspectAuthEnabled)
    }

    fun updateInspectBearer(token: String) {
        _uiState.value = _uiState.value.copy(inspectBearerToken = token)
    }

    fun updateInspectPayload(body: String) {
        _uiState.value = _uiState.value.copy(inspectPayload = body)
    }

    fun executeSelectedRoute(customPathOverride: String? = null) {
        val st = _uiState.value
        val route = st.parsedRoutes.firstOrNull { it.id == st.selectedRouteId } ?: return
        val targetPath = customPathOverride?.ifBlank { null }
            ?: if (route.fullPath.contains(":id")) {
                val sampleId = when {
                    route.basePath.contains("users") -> "u_01"
                    route.basePath.contains("tasks") -> "t_01"
                    else -> "1"
                }
                route.fullPath.replace(":id", sampleId)
            } else route.fullPath

        val bearer = if (st.inspectAuthEnabled) "Bearer ${st.inspectBearerToken.trim()}" else null
        val reqBody = if (route.method == "POST" || route.method == "PATCH") st.inspectPayload else null
        val resp = NestJsEngine.execute(
            method = route.method,
            rawUrl = targetPath,
            bodyText = reqBody,
            bearerToken = bearer,
            files = st.files,
            mockDb = st.mockDb
        )
        val record = NetworkRequestRecord(
            id = "net_${UUID.randomUUID().toString().take(8)}",
            method = route.method,
            url = targetPath,
            status = resp.status,
            latencyMs = resp.latencyMs,
            source = "INSPECT",
            requestBody = reqBody.orEmpty(),
            responseBody = resp.bodyJson.take(4000),
            headers = resp.headers
        )
        _uiState.value = _uiState.value.copy(
            inspectResponse = resp,
            networkRequests = (listOf(record) + _uiState.value.networkRequests).take(100)
        )
        resp.mutatedCollection?.let { (col, json) ->
            viewModelScope.launch { repository.saveMockCollection(col, json) }
        }
        showToast("${route.method} $targetPath → ${resp.status} (${resp.latencyMs}ms)", isError = resp.status >= 400)
    }

    fun resetMockDb() {
        viewModelScope.launch {
            repository.resetMockDb()
            showToast("MOCK DB RESET TO SEED")
        }
    }

    // Automated Testing Suite (+ Headless WebView JS Runtime Runner)
    fun setTestFilter(cat: TestSuiteCategory) {
        _uiState.value = _uiState.value.copy(testFilter = cat)
        runAutomatedTests(showToastOnFinish = false)
    }

    fun toggleAutoRunTests() {
        _uiState.value = _uiState.value.copy(autoRunTestsOnPatch = !_uiState.value.autoRunTestsOnPatch)
    }

    fun runAutomatedTests(showToastOnFinish: Boolean = true) {
        val st = _uiState.value
        val harness = HeadlessJsTestRunner.buildHarnessHtml(st.files, st.mockDb)
        val nextToken = st.jsTestRunToken + 1L
        _uiState.value = st.copy(
            isRunningTests = true,
            isRunningJsTests = true,
            jsTestHarnessHtml = harness,
            jsTestRunToken = nextToken
        )
        viewModelScope.launch {
            val summary = withContext(Dispatchers.Default) {
                TestRunnerEngine.runAllSuites(
                    files = st.files,
                    mockDb = st.mockDb,
                    filter = st.testFilter
                )
            }
            _uiState.update { current ->
                current.copy(
                    testSummary = summary,
                    isRunningTests = false
                )
            }
            // Timeout guard for headless JS runner so tests never hang if WebView is paused
            jsTestTimeoutJob?.cancel()
            jsTestTimeoutJob = viewModelScope.launch {
                delay(6000L)
                val shouldFinish = _uiState.value.isRunningJsTests && _uiState.value.jsTestRunToken == nextToken
                if (shouldFinish) {
                    _uiState.update { it.copy(isRunningJsTests = false) }
                    maybeTriggerAutoFixLoop()
                }
            }
            if (showToastOnFinish) {
                showToast(
                    "TESTS: ${summary.passedCount}/${summary.totalCount} PASS (${summary.totalDurationMs}ms)",
                    isError = summary.failedCount > 0
                )
            }
        }
    }

    fun onHeadlessJsTestResults(rawJson: String) {
        jsTestTimeoutJob?.cancel()
        val jsResults = HeadlessJsTestRunner.parseResultsJson(rawJson)
        _uiState.update { current ->
            val merged = TestRunnerEngine.mergeJsResults(current.testSummary, jsResults, current.testFilter)
            current.copy(
                testSummary = merged,
                isRunningJsTests = false
            )
        }
        maybeTriggerAutoFixLoop()
    }

    private fun maybeTriggerAutoFixLoop() {
        if (!pendingAutoFixCheck) return
        pendingAutoFixCheck = false
        val st = _uiState.value
        if (!st.autoFixLoopEnabled || st.isStreaming) return

        val failed = st.testSummary.results.filter { it.status == TestStatus.FAIL }
        if (failed.isEmpty()) {
            _uiState.value = st.copy(autoFixAttempts = 0)
            showToast("AUTO-FIX: ALL TESTS PASSING")
            return
        }
        if (st.autoFixAttempts >= st.maxAutoFixAttempts) {
            showToast("AUTO-FIX PAUSED (MAX ${st.maxAutoFixAttempts} RETRIES)", isError = true)
            return
        }

        val attempt = st.autoFixAttempts + 1
        _uiState.value = st.copy(autoFixAttempts = attempt)
        val failureReport = failed.take(5).joinToString("\n") {
            "- [${it.suiteName}] ${it.name} (${it.sourceFile}): ${it.assertionDetail}" +
                if (it.failureTrace.isNotBlank()) "\n  TRACE: ${it.failureTrace.take(240)}" else ""
        }
        val prompt = """AUTO-FIX LOOP (Attempt $attempt/${st.maxAutoFixAttempts}):
The following automated tests failed after applying the last patch:
$failureReport

Fix the root cause and return complete updated files using ```tsx file=... or ```ts file=... blocks."""
        showToast("AUTO-FIX ATTEMPT $attempt/${st.maxAutoFixAttempts}")
        sendPrompt(prompt)
    }

    fun createStarterSpecFile() {
        val path = "app.spec.ts"
        if (_uiState.value.files.any { it.path.equals(path, true) }) {
            selectFile(path)
            selectTab(StudioTab.CODE)
            return
        }
        createFile(path, TestRunnerEngine.defaultSpecTemplate())
        runAutomatedTests(showToastOnFinish = true)
    }

    fun generateAiTestSuite() {
        selectTab(StudioTab.CHAT)
        sendPrompt(
            "Write a comprehensive automated test file `app.spec.ts` with `it('...', () => { ... })` blocks using `expectStatus('GET', '/api/users', 200)`, `expectStatus('POST', '/api/users', 401)`, and `expectFileContains('App.tsx', 'Array.isArray')` covering our React components and NestJS controllers. Output inside ```ts file=app.spec.ts."
        )
    }

    // GitHub Sync
    fun updateGitConfig(owner: String, repo: String, branch: String, commitMsg: String) {
        val onMain = branch.trim().lowercase() in setOf("main", "master", "prod", "production")
        _uiState.value = _uiState.value.copy(
            gitOwner = owner,
            gitRepo = repo,
            gitBranch = branch,
            gitCommitMessage = commitMsg,
            showMainBranchWarning = onMain
        )
        viewModelScope.launch {
            repository.updateProject(
                _uiState.value.project.copy(
                    githubOwner = owner.trim(),
                    githubRepo = repo.trim(),
                    githubBranch = branch.trim().ifBlank { "main" }
                )
            )
        }
    }

    fun pullFromGitHub() {
        val st = _uiState.value
        _uiState.value = st.copy(gitBusy = true, gitError = null, gitStatusBanner = null)
        viewModelScope.launch {
            try {
                val res = gitClient.pullRepo(st.gitOwner, st.gitRepo, st.gitBranch, st.secretConfig.githubPat)
                if (res.files.isNotEmpty()) {
                    repository.createSnapshot("Before Git pull ${res.headSha.take(7)}", st.files)
                    repository.upsertFiles(res.files)
                }
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    lastCommitSha = res.headSha,
                    gitStatusBanner = "Pulled ${res.files.size} file(s) from ${res.branch} @ ${res.headSha.take(7)}"
                )
                showToast("PULLED ${res.files.size} FILES")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    gitError = e.localizedMessage ?: "GitHub pull failed."
                )
            }
        }
    }

    fun createFeatureBranch(newBranchName: String) {
        val st = _uiState.value
        _uiState.value = st.copy(gitBusy = true, gitError = null)
        viewModelScope.launch {
            try {
                val created = gitClient.createBranch(st.gitOwner, st.gitRepo, st.gitBranch, newBranchName, st.secretConfig.githubPat)
                updateGitConfig(st.gitOwner, st.gitRepo, created, st.gitCommitMessage)
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    gitStatusBanner = "Switched to new branch '$created'"
                )
                showToast("BRANCH '$created' CREATED")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    gitError = e.localizedMessage ?: "Branch creation failed."
                )
            }
        }
    }

    fun generateAiCommitMessage() {
        val st = _uiState.value
        val summary = st.gitDiffs.joinToString("\n") { "${it.status}: ${it.path}" }
        _uiState.value = st.copy(gitBusy = true, gitError = null)
        viewModelScope.launch {
            try {
                val msg = aiGateway.generateCommitMessage(summary, st.aiProviderMode, st.secretConfig)
                _uiState.value = _uiState.value.copy(gitCommitMessage = msg, gitBusy = false)
                showToast("AI COMMIT MESSAGE READY")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    gitError = e.localizedMessage ?: "Could not generate commit message."
                )
            }
        }
    }

    fun pushToGitHub() {
        val st = _uiState.value
        _uiState.value = st.copy(gitBusy = true, gitError = null, gitStatusBanner = null)
        viewModelScope.launch {
            try {
                val res = gitClient.commitAndPush(
                    owner = st.gitOwner,
                    repo = st.gitRepo,
                    branch = st.gitBranch,
                    commitMessage = st.gitCommitMessage,
                    files = st.files,
                    pat = st.secretConfig.githubPat
                )
                val stripNote = if (res.strippedFiles.isNotEmpty()) " (${res.strippedFiles.size} secret item(s) stripped)" else ""
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    lastCommitSha = res.commitSha,
                    gitStatusBanner = "Pushed ${res.committedCount} file(s) to ${res.branch} @ ${res.commitSha.take(7)}$stripNote"
                )
                showToast("PUSHED @ ${res.commitSha.take(7)}")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    gitBusy = false,
                    gitError = e.localizedMessage ?: "GitHub push failed."
                )
            }
        }
    }

    // Secrets & Settings
    fun saveSecrets(config: SecretConfig) {
        viewModelScope.launch {
            repository.saveSecretConfig(config)
            _uiState.value = _uiState.value.copy(secretConfig = config, overlay = StudioOverlay.NONE)
            collabEngine.configureIdentity(config.collabDisplayName, collabState.value.roomId)
            showToast("SECRETS SAVED (ISOLATED STORE)")
        }
    }

    fun clearAllSecrets() {
        viewModelScope.launch {
            repository.clearAllSecrets()
            val cleared = SecretConfig(collabDisplayName = _uiState.value.secretConfig.collabDisplayName)
            _uiState.value = _uiState.value.copy(secretConfig = cleared)
            showToast("BYOK & PAT SECRETS WIPED")
        }
    }

    // Collaboration Controls
    fun connectCollabRelay(relayUrl: String, roomId: String, displayName: String) {
        collabEngine.connectWebSocket(relayUrl, roomId, displayName)
        viewModelScope.launch {
            repository.saveSecretConfig(
                _uiState.value.secretConfig.copy(
                    collabRelayUrl = relayUrl.trim(),
                    collabDisplayName = displayName.trim().ifBlank { "Architect" }
                )
            )
        }
    }

    fun startCollabSimulation() {
        collabEngine.startPeerSimulation(_uiState.value.files.map { it.path })
        showToast("SIMULATED PEERS ACTIVE (LOCAL DEMO)")
    }

    fun disconnectCollab() {
        collabEngine.disconnect()
        showToast("COLLAB DISCONNECTED")
    }

    // Exports & Backup Restore
    fun exportStandaloneHtml() {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val file = ExportManager.exportStandaloneHtml(ctx, _uiState.value.files, _uiState.value.mockDb)
                ExportManager.shareFile(ctx, file, "text/html", "ARTYVERSE Standalone HTML")
                showToast("EXPORTED HTML BUNDLE")
            } catch (e: Exception) {
                showToast("HTML export failed: ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun exportProjectZip() {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val st = _uiState.value
                val file = ExportManager.exportProjectZip(ctx, st.project.name, st.files, st.mockDb)
                ExportManager.shareFile(ctx, file, "application/zip", "ARTYVERSE Project ZIP")
                showToast("EXPORTED PROJECT ZIP (NO SECRETS)")
            } catch (e: Exception) {
                showToast("ZIP export failed: ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun exportWorkspaceJson() {
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val st = _uiState.value
                val file = ExportManager.exportWorkspaceJsonFile(ctx, st.project, st.files, st.mockDb)
                ExportManager.shareFile(ctx, file, "application/json", "ARTYVERSE Workspace Backup JSON")
                showToast("EXPORTED JSON BACKUP (NO SECRETS)")
            } catch (e: Exception) {
                showToast("JSON export failed: ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun restoreWorkspaceFromJsonUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = getApplication<Application>().contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read selected file")
                val (files, db) = ExportManager.parseWorkspaceBackup(raw)
                repository.createSnapshot("Pre-restore backup", _uiState.value.files)
                repository.upsertFiles(files)
                db.forEach { (k, v) -> repository.saveMockCollection(k, v) }
                _uiState.value = _uiState.value.copy(overlay = StudioOverlay.NONE)
                showToast("RESTORED ${files.size} FILE(S)")
            } catch (e: Exception) {
                showToast("Restore failed: ${e.localizedMessage}", isError = true)
            }
        }
    }

    fun openPreviewInExternalBrowser() {
        try {
            val ctx = getApplication<Application>()
            val file = ExportManager.exportStandaloneHtml(ctx, _uiState.value.files, _uiState.value.mockDb)
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(viewIntent)
        } catch (e: Exception) {
            showToast("Opening HTML share sheet instead")
            exportStandaloneHtml()
        }
    }

    fun resetWorkspaceToSeed() {
        viewModelScope.launch {
            repository.createSnapshot("Pre-seed reset", _uiState.value.files)
            repository.seedWorkspace()
            showToast("WORKSPACE RESET TO v3.0 SEED")
        }
    }

    fun showToast(text: String, isError: Boolean = false) {
        toastJob?.cancel()
        val msg = ToastMessage(UUID.randomUUID().toString(), text, isError)
        _uiState.update { it.copy(toast = msg) }
        toastJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { current ->
                if (current.toast?.id == msg.id) current.copy(toast = null) else current
            }
        }
    }

    override fun onCleared() {
        collabEngine.disconnect()
        super.onCleared()
    }

    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
