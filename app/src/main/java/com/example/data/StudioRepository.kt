package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "StudioRepository"

private const val KEY_OPENAI_URL = "openai_base_url"
private const val KEY_OPENAI_MODEL = "openai_model"
private const val KEY_OPENAI_KEY = "openai_api_key"
private const val KEY_GITHUB_PAT = "github_pat"
private const val KEY_COLLAB_URL = "collab_relay_url"
private const val KEY_COLLAB_NAME = "collab_display_name"
private const val KEY_ACTIVE_PROJECT = "active_project_id"

@OptIn(ExperimentalCoroutinesApi::class)
class StudioRepository(context: Context) {
    private val dao: StudioDao? = try {
        ArtyverseDatabase.getInstance(context).studioDao()
    } catch (e: Exception) {
        Log.e(TAG, "Room init failed; falling back to in-memory/SharedPreferences", e)
        null
    }

    // Safe fallback Preferences for isolated storage if Room fails
    private val fallbackPrefs = context.getSharedPreferences("artyverse_fallback_v4", Context.MODE_PRIVATE)
    private val secretsPrefs = context.getSharedPreferences("artyverse_secrets_isolated", Context.MODE_PRIVATE)

    private val _usingFallback = MutableStateFlow(dao == null)
    val usingFallback = _usingFallback.asStateFlow()

    private val _activeProjectId = MutableStateFlow(
        fallbackPrefs.getString(KEY_ACTIVE_PROJECT, DEFAULT_PROJECT_ID).orEmpty().ifBlank { DEFAULT_PROJECT_ID }
    )
    val activeProjectId = _activeProjectId.asStateFlow()

    // In-memory fallback maps keyed by projectId
    private val _fallbackProjects = MutableStateFlow(listOf(ArtyverseSeed.defaultProject))
    private val _fallbackFilesByProj = MutableStateFlow(
        mapOf(DEFAULT_PROJECT_ID to ArtyverseSeed.initialFiles)
    )
    private val _fallbackMessagesByProj = MutableStateFlow(
        mapOf(DEFAULT_PROJECT_ID to ArtyverseSeed.initialMessages)
    )
    private val _fallbackMockDbByProj = MutableStateFlow(
        mapOf(DEFAULT_PROJECT_ID to seedMockDbEntities(DEFAULT_PROJECT_ID))
    )
    private val _fallbackSnapshotsByProj = MutableStateFlow<Map<String, List<SnapshotEntity>>>(emptyMap())

    val allProjectsFlow: Flow<List<ProjectEntity>> =
        dao?.observeAllProjects() ?: _fallbackProjects

    val projectFlow: Flow<ProjectEntity?> = _activeProjectId.flatMapLatest { pid ->
        dao?.observeProject(pid) ?: _fallbackProjects.map { list -> list.firstOrNull { it.id == pid } }
    }

    val filesFlow: Flow<List<StudioFileEntity>> = _activeProjectId.flatMapLatest { pid ->
        dao?.observeFiles(pid) ?: _fallbackFilesByProj.map { it[pid].orEmpty() }
    }

    val messagesFlow: Flow<List<ChatMessageEntity>> = _activeProjectId.flatMapLatest { pid ->
        dao?.observeMessages(pid) ?: _fallbackMessagesByProj.map { it[pid].orEmpty() }
    }

    val mockDbFlow: Flow<List<MockDbEntity>> = _activeProjectId.flatMapLatest { pid ->
        dao?.observeMockDb(pid) ?: _fallbackMockDbByProj.map { it[pid].orEmpty() }
    }

    val snapshotsFlow: Flow<List<SnapshotEntity>> = _activeProjectId.flatMapLatest { pid ->
        dao?.observeSnapshots(pid) ?: _fallbackSnapshotsByProj.map { it[pid].orEmpty() }
    }

    suspend fun initializeOrRecover() = withContext(Dispatchers.IO) {
        if (dao == null) {
            _usingFallback.value = true
            return@withContext
        }
        try {
            val allProjects = dao.getAllProjects()
            if (allProjects.isEmpty()) {
                Log.i(TAG, "Seeding initial workspace v$STUDIO_SCHEMA_VERSION into $STUDIO_DB_NAME")
                seedWorkspace(DEFAULT_PROJECT_ID, ArtyverseSeed.defaultProject.name)
                setActiveProjectId(DEFAULT_PROJECT_ID)
                return@withContext
            }

            // Ensure currently selected project exists; fallback to first available
            val targetId = _activeProjectId.value.takeIf { id -> allProjects.any { it.id == id } }
                ?: allProjects.first().id
            setActiveProjectId(targetId)

            val existingProject = dao.getProject(targetId)
            val existingFiles = dao.getFiles(targetId)
            val schemaValid = existingProject != null &&
                existingProject.schemaVersion == STUDIO_SCHEMA_VERSION &&
                existingFiles.isNotEmpty() &&
                existingFiles.all { it.path.isNotBlank() && it.id.isNotBlank() }

            if (!schemaValid) {
                Log.i(TAG, "Repairing workspace $targetId for v$STUDIO_SCHEMA_VERSION")
                seedWorkspace(targetId, existingProject?.name ?: ArtyverseSeed.defaultProject.name)
            }
        } catch (e: Exception) {
            Log.e(TAG, "DB schema check failed; attempting clean reseed", e)
            try {
                seedWorkspace(DEFAULT_PROJECT_ID, ArtyverseSeed.defaultProject.name)
                setActiveProjectId(DEFAULT_PROJECT_ID)
            } catch (inner: Exception) {
                Log.e(TAG, "Clean reseed failed; switching to in-memory fallback", inner)
                _usingFallback.value = true
            }
        }
    }

    private fun setActiveProjectId(projectId: String) {
        _activeProjectId.value = projectId
        fallbackPrefs.edit().putString(KEY_ACTIVE_PROJECT, projectId).apply()
    }

    suspend fun switchProject(projectId: String) = withContext(Dispatchers.IO) {
        setActiveProjectId(projectId)
    }

    suspend fun createProject(rawName: String, cloneFromCurrent: Boolean = false): ProjectEntity =
        withContext(Dispatchers.IO) {
            val cleanName = rawName.trim().ifBlank { "WORKSPACE ${(System.currentTimeMillis() % 1000)}" }
            val newId = "proj_${UUID.randomUUID().toString().take(8)}"
            val sourceId = _activeProjectId.value
            val now = System.currentTimeMillis()
            val newProj = ProjectEntity(
                id = newId,
                name = cleanName.uppercase().take(36),
                schemaVersion = STUDIO_SCHEMA_VERSION,
                activeModel = ArtyverseSeed.DEFAULT_MODEL,
                updatedAt = now
            )

            val sourceFiles = if (cloneFromCurrent) {
                (dao?.getFiles(sourceId) ?: _fallbackFilesByProj.value[sourceId].orEmpty())
                    .ifEmpty { ArtyverseSeed.initialFiles }
            } else {
                ArtyverseSeed.initialFiles
            }
            val newFiles = sourceFiles.map { f ->
                f.copy(
                    id = "file_${UUID.randomUUID().toString().take(8)}",
                    projectId = newId,
                    lastSyncedSha = null,
                    crdtVersion = 1L,
                    updatedAt = now
                )
            }

            val sourceDb = if (cloneFromCurrent) {
                val live = dao?.getMockDb(sourceId) ?: _fallbackMockDbByProj.value[sourceId].orEmpty()
                if (live.isNotEmpty()) live.map { it.collectionKey to it.recordsJson }
                else ArtyverseSeed.initialMockDb.toList()
            } else {
                ArtyverseSeed.initialMockDb.toList()
            }
            val newDbEntities = sourceDb.map { (col, json) ->
                MockDbEntity(
                    id = MockDbEntity.keyFor(newId, col),
                    projectId = newId,
                    collectionKey = col,
                    recordsJson = json,
                    updatedAt = now
                )
            }

            val welcomeMsg = ChatMessageEntity(
                id = "msg_welcome_${UUID.randomUUID().toString().take(6)}",
                projectId = newId,
                role = "assistant",
                modelTag = "SYSTEM // v3.0",
                content = if (cloneFromCurrent) {
                    "Cloned workspace **$cleanName** with ${newFiles.size} file(s) and isolated Mock DB."
                } else {
                    "Created fresh workspace **$cleanName** with ${newFiles.size} seeded files and isolated Mock DB."
                },
                createdAt = now
            )

            _fallbackProjects.value = listOf(newProj) + _fallbackProjects.value
            _fallbackFilesByProj.value = _fallbackFilesByProj.value + (newId to newFiles)
            _fallbackMockDbByProj.value = _fallbackMockDbByProj.value + (newId to newDbEntities)
            _fallbackMessagesByProj.value = _fallbackMessagesByProj.value + (newId to listOf(welcomeMsg))
            _fallbackSnapshotsByProj.value = _fallbackSnapshotsByProj.value + (newId to emptyList())

            try {
                dao?.let { d ->
                    d.upsertProject(newProj)
                    d.upsertFiles(newFiles)
                    newDbEntities.forEach { d.upsertMockCollection(it) }
                    d.upsertMessage(welcomeMsg)
                }
            } catch (e: Exception) {
                Log.e(TAG, "createProject DB error", e)
            }

            setActiveProjectId(newId)
            newProj
        }

    suspend fun renameProject(projectId: String, newName: String) = withContext(Dispatchers.IO) {
        val clean = newName.trim().ifBlank { return@withContext }.uppercase().take(36)
        val now = System.currentTimeMillis()
        _fallbackProjects.value = _fallbackProjects.value.map { p ->
            if (p.id == projectId) p.copy(name = clean, updatedAt = now) else p
        }
        try {
            val existing = dao?.getProject(projectId) ?: return@withContext
            dao.upsertProject(existing.copy(name = clean, updatedAt = now))
        } catch (e: Exception) {
            Log.e(TAG, "renameProject error", e)
        }
    }

    suspend fun deleteProject(projectId: String): Boolean = withContext(Dispatchers.IO) {
        val currentList = try {
            dao?.getAllProjects() ?: _fallbackProjects.value
        } catch (_: Exception) {
            _fallbackProjects.value
        }
        if (currentList.size <= 1) return@withContext false

        _fallbackProjects.value = _fallbackProjects.value.filterNot { it.id == projectId }
        _fallbackFilesByProj.value = _fallbackFilesByProj.value - projectId
        _fallbackMockDbByProj.value = _fallbackMockDbByProj.value - projectId
        _fallbackMessagesByProj.value = _fallbackMessagesByProj.value - projectId
        _fallbackSnapshotsByProj.value = _fallbackSnapshotsByProj.value - projectId

        try {
            dao?.let { d ->
                d.clearFiles(projectId)
                d.clearMessages(projectId)
                d.clearMockDb(projectId)
                d.clearSnapshots(projectId)
                d.deleteProject(projectId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteProject error", e)
        }

        if (_activeProjectId.value == projectId) {
            val nextId = currentList.firstOrNull { it.id != projectId }?.id ?: DEFAULT_PROJECT_ID
            setActiveProjectId(nextId)
        }
        true
    }

    suspend fun seedWorkspace(
        projectId: String = _activeProjectId.value,
        projectName: String = ArtyverseSeed.defaultProject.name
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val seededProject = ProjectEntity(
            id = projectId,
            name = projectName,
            schemaVersion = STUDIO_SCHEMA_VERSION,
            activeModel = ArtyverseSeed.DEFAULT_MODEL,
            updatedAt = now
        )
        val seededFiles = ArtyverseSeed.initialFiles.map { f ->
            f.copy(
                id = if (projectId == DEFAULT_PROJECT_ID) f.id else "file_${UUID.randomUUID().toString().take(8)}",
                projectId = projectId,
                updatedAt = now
            )
        }
        val seededDb = seedMockDbEntities(projectId)
        val seededMsgs = ArtyverseSeed.initialMessages.map { m ->
            m.copy(
                id = if (projectId == DEFAULT_PROJECT_ID) m.id else "msg_${UUID.randomUUID().toString().take(8)}",
                projectId = projectId,
                createdAt = now
            )
        }

        try {
            dao?.let { d ->
                d.upsertProject(seededProject)
                d.clearFiles(projectId)
                d.upsertFiles(seededFiles)
                d.clearMockDb(projectId)
                seededDb.forEach { d.upsertMockCollection(it) }
                d.clearMessages(projectId)
                seededMsgs.forEach { d.upsertMessage(it) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "seedWorkspace DB error", e)
            _usingFallback.value = true
        }

        val projMap = _fallbackProjects.value.associateBy { it.id }.toMutableMap()
        projMap[projectId] = seededProject
        _fallbackProjects.value = projMap.values.sortedByDescending { it.updatedAt }
        _fallbackFilesByProj.value = _fallbackFilesByProj.value + (projectId to seededFiles)
        _fallbackMockDbByProj.value = _fallbackMockDbByProj.value + (projectId to seededDb)
        _fallbackMessagesByProj.value = _fallbackMessagesByProj.value + (projectId to seededMsgs)
    }

    suspend fun updateProject(project: ProjectEntity) = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        val map = _fallbackProjects.value.associateBy { it.id }.toMutableMap()
        map[updated.id] = updated
        _fallbackProjects.value = map.values.sortedByDescending { it.updatedAt }
        try {
            dao?.upsertProject(updated)
        } catch (e: Exception) {
            Log.e(TAG, "updateProject error", e)
        }
    }

    suspend fun upsertFile(file: StudioFileEntity) = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val existingId = try {
            dao?.getFiles(pid)?.firstOrNull { it.path.equals(file.path, ignoreCase = true) }?.id
        } catch (_: Exception) {
            null
        } ?: _fallbackFilesByProj.value[pid].orEmpty()
            .firstOrNull { it.path.equals(file.path, ignoreCase = true) }?.id
        val stamped = file.copy(
            id = existingId ?: file.id,
            projectId = pid,
            updatedAt = System.currentTimeMillis()
        )
        val current = _fallbackFilesByProj.value[pid].orEmpty()
        val next = current.filterNot { it.id == stamped.id || it.path.equals(stamped.path, ignoreCase = true) } + stamped
        _fallbackFilesByProj.value = _fallbackFilesByProj.value + (pid to next)
        try {
            dao?.upsertFile(stamped)
        } catch (e: Exception) {
            Log.e(TAG, "upsertFile error", e)
        }
    }

    suspend fun upsertFiles(files: List<StudioFileEntity>) = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext
        val pid = _activeProjectId.value
        val existingByPath = mutableMapOf<String, String>()
        _fallbackFilesByProj.value[pid].orEmpty().forEach {
            existingByPath[it.path.lowercase()] = it.id
        }
        try {
            dao?.getFiles(pid)?.forEach {
                existingByPath[it.path.lowercase()] = it.id
            }
        } catch (_: Exception) {
        }
        val now = System.currentTimeMillis()
        // Deduplicate incoming batch itself by case-insensitive path while preserving existing DB row IDs
        val dedupedByPath = linkedMapOf<String, StudioFileEntity>()
        files.forEach { file ->
            val key = file.path.lowercase()
            val resolvedId = existingByPath[key] ?: dedupedByPath[key]?.id ?: file.id
            existingByPath[key] = resolvedId
            dedupedByPath[key] = file.copy(id = resolvedId, projectId = pid, updatedAt = now)
        }
        val scoped = dedupedByPath.values.toList()
        val map = _fallbackFilesByProj.value[pid].orEmpty().associateBy { it.path.lowercase() }.toMutableMap()
        scoped.forEach { map[it.path.lowercase()] = it }
        _fallbackFilesByProj.value = _fallbackFilesByProj.value + (pid to map.values.toList())
        try {
            dao?.upsertFiles(scoped)
        } catch (e: Exception) {
            Log.e(TAG, "upsertFiles error", e)
        }
    }

    suspend fun deleteFile(fileId: String) = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val current = _fallbackFilesByProj.value[pid].orEmpty()
        _fallbackFilesByProj.value = _fallbackFilesByProj.value + (pid to current.filterNot { it.id == fileId })
        try {
            dao?.deleteFile(fileId)
        } catch (e: Exception) {
            Log.e(TAG, "deleteFile error", e)
        }
    }

    suspend fun createSnapshot(label: String, files: List<StudioFileEntity>): SnapshotEntity =
        withContext(Dispatchers.IO) {
            val pid = _activeProjectId.value
            val arr = JSONArray()
            files.forEach { f ->
                arr.put(
                    JSONObject().apply {
                        put("id", f.id)
                        put("path", f.path)
                        put("language", f.language)
                        put("category", f.category)
                        put("content", f.content)
                        put("lastSyncedSha", f.lastSyncedSha ?: JSONObject.NULL)
                    }
                )
            }
            val snap = SnapshotEntity(
                id = "snap_${UUID.randomUUID().toString().take(8)}",
                projectId = pid,
                label = label,
                filesJson = arr.toString()
            )
            val current = _fallbackSnapshotsByProj.value[pid].orEmpty()
            _fallbackSnapshotsByProj.value = _fallbackSnapshotsByProj.value + (pid to (listOf(snap) + current.take(29)))
            try {
                dao?.insertSnapshot(snap)
            } catch (e: Exception) {
                Log.e(TAG, "createSnapshot error", e)
            }
            snap
        }

    suspend fun restoreSnapshot(snapshotId: String): List<StudioFileEntity>? = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        try {
            val snap = dao?.getSnapshot(snapshotId)
                ?: _fallbackSnapshotsByProj.value[pid].orEmpty().firstOrNull { it.id == snapshotId }
                ?: return@withContext null
            val targetProj = snap.projectId.ifBlank { pid }
            val arr = JSONArray(snap.filesJson)
            val restored = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.optString("path", "")
                    if (path.isBlank()) continue
                    add(
                        StudioFileEntity(
                            id = obj.optString("id", "file_${UUID.randomUUID().toString().take(8)}"),
                            projectId = targetProj,
                            path = path,
                            language = obj.optString("language", inferLanguage(path)),
                            category = obj.optString("category", inferCategory(path)),
                            content = obj.optString("content", ""),
                            lastSyncedSha = obj.optString("lastSyncedSha").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            if (restored.isNotEmpty()) {
                dao?.clearFiles(targetProj)
                dao?.upsertFiles(restored)
                _fallbackFilesByProj.value = _fallbackFilesByProj.value + (targetProj to restored)
                return@withContext restored
            }
        } catch (e: Exception) {
            Log.e(TAG, "restoreSnapshot error", e)
        }
        null
    }

    suspend fun upsertMessage(message: ChatMessageEntity) = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val scoped = message.copy(projectId = pid)
        val current = _fallbackMessagesByProj.value[pid].orEmpty().toMutableList()
        val idx = current.indexOfFirst { it.id == scoped.id }
        if (idx >= 0) current[idx] = scoped else current.add(scoped)
        _fallbackMessagesByProj.value = _fallbackMessagesByProj.value + (pid to current)
        try {
            dao?.upsertMessage(scoped)
        } catch (e: Exception) {
            Log.e(TAG, "upsertMessage error", e)
        }
    }

    suspend fun clearMessages() = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val seeded = ArtyverseSeed.initialMessages.map {
            it.copy(id = "msg_${UUID.randomUUID().toString().take(8)}", projectId = pid, createdAt = System.currentTimeMillis())
        }
        _fallbackMessagesByProj.value = _fallbackMessagesByProj.value + (pid to seeded)
        try {
            dao?.clearMessages(pid)
            seeded.forEach { dao?.upsertMessage(it) }
        } catch (e: Exception) {
            Log.e(TAG, "clearMessages error", e)
        }
    }

    suspend fun saveMockCollection(collectionKey: String, recordsJson: String) = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val entity = MockDbEntity(
            id = MockDbEntity.keyFor(pid, collectionKey),
            projectId = pid,
            collectionKey = collectionKey,
            recordsJson = recordsJson
        )
        val current = _fallbackMockDbByProj.value[pid].orEmpty()
        _fallbackMockDbByProj.value = _fallbackMockDbByProj.value + (
            pid to (current.filterNot { it.collectionKey == collectionKey } + entity)
        )
        try {
            dao?.upsertMockCollection(entity)
        } catch (e: Exception) {
            Log.e(TAG, "saveMockCollection error", e)
        }
    }

    suspend fun resetMockDb() = withContext(Dispatchers.IO) {
        val pid = _activeProjectId.value
        val seeded = seedMockDbEntities(pid)
        _fallbackMockDbByProj.value = _fallbackMockDbByProj.value + (pid to seeded)
        try {
            dao?.clearMockDb(pid)
            seeded.forEach { dao?.upsertMockCollection(it) }
        } catch (e: Exception) {
            Log.e(TAG, "resetMockDb error", e)
        }
    }

    // Isolated Secrets API (AES-256-GCM encrypted via AndroidKeyStore; never logged or exported)
    suspend fun loadSecretConfig(): SecretConfig = withContext(Dispatchers.IO) {
        try {
            val map = dao?.getAllSecrets()?.associate { it.keyName to it.secretValue }.orEmpty()
            val rawOpenAiKey = map[KEY_OPENAI_KEY] ?: secretsPrefs.getString(KEY_OPENAI_KEY, "").orEmpty()
            val rawGithubPat = map[KEY_GITHUB_PAT] ?: secretsPrefs.getString(KEY_GITHUB_PAT, "").orEmpty()
            SecretConfig(
                openaiBaseUrl = map[KEY_OPENAI_URL] ?: secretsPrefs.getString(KEY_OPENAI_URL, "https://api.openai.com/v1").orEmpty(),
                openaiModel = map[KEY_OPENAI_MODEL] ?: secretsPrefs.getString(KEY_OPENAI_MODEL, "gpt-4o-mini").orEmpty(),
                openaiApiKey = SecretCrypto.decrypt(rawOpenAiKey),
                githubPat = SecretCrypto.decrypt(rawGithubPat),
                collabRelayUrl = map[KEY_COLLAB_URL] ?: secretsPrefs.getString(KEY_COLLAB_URL, "").orEmpty(),
                collabDisplayName = map[KEY_COLLAB_NAME] ?: secretsPrefs.getString(KEY_COLLAB_NAME, "Architect").orEmpty()
            )
        } catch (_: Exception) {
            Log.e(TAG, "Failed reading secret store metadata")
            SecretConfig()
        }
    }

    suspend fun saveSecretConfig(config: SecretConfig) = withContext(Dispatchers.IO) {
        val encOpenAi = SecretCrypto.encrypt(config.openaiApiKey.trim())
        val encPat = SecretCrypto.encrypt(config.githubPat.trim())
        val entries = mapOf(
            KEY_OPENAI_URL to config.openaiBaseUrl.trim(),
            KEY_OPENAI_MODEL to config.openaiModel.trim(),
            KEY_OPENAI_KEY to encOpenAi,
            KEY_GITHUB_PAT to encPat,
            KEY_COLLAB_URL to config.collabRelayUrl.trim(),
            KEY_COLLAB_NAME to config.collabDisplayName.trim().ifBlank { "Architect" }
        )
        val editor = secretsPrefs.edit()
        entries.forEach { (k, v) -> editor.putString(k, v) }
        editor.apply()
        try {
            entries.forEach { (k, v) ->
                if (v.isEmpty()) dao?.deleteSecret(k) else dao?.upsertSecret(SecretEntity(k, v))
            }
        } catch (_: Exception) {
            Log.e(TAG, "Failed persisting secret store")
        }
        fallbackPrefs.edit().putLong("last_secret_update", System.currentTimeMillis()).apply()
    }

    suspend fun clearAllSecrets() = withContext(Dispatchers.IO) {
        secretsPrefs.edit().remove(KEY_OPENAI_KEY).remove(KEY_GITHUB_PAT).apply()
        listOf(KEY_OPENAI_KEY, KEY_GITHUB_PAT).forEach { key ->
            try {
                dao?.deleteSecret(key)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private fun seedMockDbEntities(projectId: String): List<MockDbEntity> =
            ArtyverseSeed.initialMockDb.map { (k, v) ->
                MockDbEntity(
                    id = MockDbEntity.keyFor(projectId, k),
                    projectId = projectId,
                    collectionKey = k,
                    recordsJson = v
                )
            }

        fun inferLanguage(path: String): String = when {
            path.endsWith(".tsx", true) -> "tsx"
            path.endsWith(".jsx", true) -> "jsx"
            path.endsWith(".ts", true) -> "typescript"
            path.endsWith(".js", true) -> "javascript"
            path.endsWith(".css", true) -> "css"
            path.endsWith(".html", true) -> "html"
            path.endsWith(".json", true) -> "json"
            path.endsWith(".md", true) -> "markdown"
            else -> "plaintext"
        }

        fun inferCategory(path: String): String = when {
            path.contains(".spec.", true) || path.contains(".test.", true) -> "test"
            path.contains(".controller.", true) || path.contains(".dto.", true) ||
                path.contains(".service.", true) || path.contains(".module.", true) -> "backend"
            path.contains("types.", true) || path.contains("shared", true) -> "shared"
            else -> "frontend"
        }
    }
}
