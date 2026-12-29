package com.example.engine

import android.util.Base64
import com.example.ai.PatchParser
import com.example.data.GitDiffItem
import com.example.data.StudioFileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class GitPullResult(
    val files: List<StudioFileEntity>,
    val headSha: String,
    val branch: String
)

data class GitPushResult(
    val commitSha: String,
    val branch: String,
    val committedCount: Int,
    val strippedFiles: List<String>
)

class GitHubSyncClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun buildRequest(url: String, pat: String): Request.Builder =
        Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("X-GitHub-Api-Version", "2022-11-28")
            .apply {
                if (pat.isNotBlank()) addHeader("Authorization", "Bearer ${pat.trim()}")
            }

    internal fun encodePathSegments(raw: String): String =
        raw.trim('/').split('/')
            .filter { it.isNotEmpty() }
            .joinToString("/") { seg -> URLEncoder.encode(seg, "UTF-8").replace("+", "%20") }

    internal fun encodeQueryValue(raw: String): String =
        URLEncoder.encode(raw.trim(), "UTF-8").replace("+", "%20")

    private fun mapHttpError(code: Int, action: String, repo: String): String = when (code) {
        401 -> "401 Unauthorized: GitHub PAT is invalid or expired. Update it in Settings & Secrets."
        403 -> "403 Forbidden: Token lacks 'repo' scope or rate limit hit for $repo."
        404 -> "404 Not Found: Repository or branch not found ($repo) during $action. Verify owner/repo & token access."
        409 -> "409 Conflict: Remote branch moved ahead. Pull latest changes first."
        422 -> "422 Unprocessable Entity: GitHub rejected the $action payload (empty repo or invalid branch name)."
        else -> "GitHub HTTP $code during $action."
    }

    fun computeLocalDiff(files: List<StudioFileEntity>): Pair<List<GitDiffItem>, List<String>> {
        val diffs = mutableListOf<GitDiffItem>()
        val stripped = mutableListOf<String>()
        files.forEach { f ->
            if (PatchParser.isSecretFile(f.path)) {
                stripped.add(f.path)
                diffs.add(GitDiffItem(f.path, "STRIPPED", "Secret file blocked (.env/key)"))
            } else {
                val (_, count) = PatchParser.scrubSecrets(f.content)
                if (count > 0) {
                    diffs.add(GitDiffItem(f.path, "MODIFIED", "$count token pattern(s) auto-redacted"))
                } else if (f.lastSyncedSha == null) {
                    diffs.add(GitDiffItem(f.path, "ADDED", "Local file"))
                } else {
                    diffs.add(GitDiffItem(f.path, "MODIFIED", "SHA ${f.lastSyncedSha.take(7)}"))
                }
            }
        }
        return diffs to stripped
    }

    suspend fun pullRepo(
        owner: String,
        repo: String,
        branch: String,
        pat: String
    ): GitPullResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanBranch = branch.trim().ifBlank { "main" }
        require(cleanOwner.isNotBlank() && cleanRepo.isNotBlank()) { "Enter GitHub owner and repo name." }
        val repoSlug = "$cleanOwner/$cleanRepo"

        // 1. Fetch branch ref SHA
        val encodedBranchPath = encodePathSegments(cleanBranch)
        val encodedBranchQuery = encodeQueryValue(cleanBranch)
        val refReq = buildRequest("https://api.github.com/repos/$repoSlug/git/ref/heads/$encodedBranchPath", pat).get().build()
        val headSha = client.newCall(refReq).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "pull ref", repoSlug))
            val obj = JSONObject(resp.body?.string().orEmpty())
            obj.getJSONObject("object").getString("sha")
        }

        // 2. Fetch recursive tree
        val treeReq = buildRequest("https://api.github.com/repos/$repoSlug/git/trees/$headSha?recursive=1", pat).get().build()
        val treeEntries = client.newCall(treeReq).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "pull tree", repoSlug))
            val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("tree") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    if (item.optString("type") != "blob") continue
                    val path = item.optString("path")
                    val sha = item.optString("sha")
                    val size = item.optLong("size", 0L)
                    if (size > 200_000L || PatchParser.isSecretFile(path)) continue
                    if (isSupportedCodeFile(path)) add(path to sha)
                }
            }.take(24)
        }

        // 3. Download file contents
        val pulled = mutableListOf<StudioFileEntity>()
        for ((path, sha) in treeEntries) {
            val encodedPath = encodePathSegments(path)
            val contentReq = buildRequest("https://api.github.com/repos/$repoSlug/contents/$encodedPath?ref=$encodedBranchQuery", pat).get().build()
            client.newCall(contentReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use
                val obj = JSONObject(resp.body?.string().orEmpty())
                val encoded = obj.optString("content", "").replace("\n", "")
                val decoded = try {
                    String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
                } catch (_: Exception) { "" }
                val (clean, _) = PatchParser.scrubSecrets(decoded)
                pulled.add(
                    StudioFileEntity(
                        id = "gh_${UUID.randomUUID().toString().take(8)}",
                        path = path,
                        language = inferLang(path),
                        category = inferCat(path),
                        content = clean,
                        lastSyncedSha = sha
                    )
                )
            }
        }
        GitPullResult(files = pulled, headSha = headSha, branch = cleanBranch)
    }

    suspend fun createBranch(
        owner: String,
        repo: String,
        fromBranch: String,
        newBranch: String,
        pat: String
    ): String = withContext(Dispatchers.IO) {
        val repoSlug = "${owner.trim()}/${repo.trim()}"
        require(pat.isNotBlank()) { "GitHub PAT is required to create branches." }
        val target = newBranch.trim().replace(Regex("[^a-zA-Z0-9._/-]"), "-")
        require(target.isNotBlank()) { "Enter a valid branch name." }

        val encodedFromBranch = encodePathSegments(fromBranch)
        val refReq = buildRequest("https://api.github.com/repos/$repoSlug/git/ref/heads/$encodedFromBranch", pat).get().build()
        val baseSha = client.newCall(refReq).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "read base branch", repoSlug))
            JSONObject(resp.body?.string().orEmpty()).getJSONObject("object").getString("sha")
        }

        val createBody = JSONObject().apply {
            put("ref", "refs/heads/$target")
            put("sha", baseSha)
        }
        val createReq = buildRequest("https://api.github.com/repos/$repoSlug/git/refs", pat)
            .post(createBody.toString().toRequestBody(jsonType)).build()
        client.newCall(createReq).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "create branch", repoSlug))
        }
        target
    }

    suspend fun commitAndPush(
        owner: String,
        repo: String,
        branch: String,
        commitMessage: String,
        files: List<StudioFileEntity>,
        pat: String
    ): GitPushResult = withContext(Dispatchers.IO) {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanBranch = branch.trim().ifBlank { "main" }
        val repoSlug = "$cleanOwner/$cleanRepo"
        require(cleanOwner.isNotBlank() && cleanRepo.isNotBlank()) { "Enter GitHub owner and repo name." }
        require(pat.isNotBlank()) { "GitHub PAT is required to push commits. Add it in Settings & Secrets." }
        require(commitMessage.isNotBlank()) { "Enter a commit message." }

        // 1. Get HEAD commit SHA
        val encodedBranchPath = encodePathSegments(cleanBranch)
        val refUrl = "https://api.github.com/repos/$repoSlug/git/ref/heads/$encodedBranchPath"
        val headCommitSha = client.newCall(buildRequest(refUrl, pat).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "read branch HEAD", repoSlug))
            JSONObject(resp.body?.string().orEmpty()).getJSONObject("object").getString("sha")
        }

        // 2. Get base tree SHA
        val commitObjUrl = "https://api.github.com/repos/$repoSlug/git/commits/$headCommitSha"
        val baseTreeSha = client.newCall(buildRequest(commitObjUrl, pat).get().build()).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "read HEAD commit", repoSlug))
            JSONObject(resp.body?.string().orEmpty()).getJSONObject("tree").getString("sha")
        }

        // 3. Filter secrets & create blobs
        val strippedFiles = mutableListOf<String>()
        val treeArr = JSONArray()
        var committedCount = 0

        for (file in files) {
            if (PatchParser.isSecretFile(file.path)) {
                strippedFiles.add(file.path)
                continue
            }
            val (sanitized, redacted) = PatchParser.scrubSecrets(file.content)
            if (redacted > 0) strippedFiles.add("${file.path} ($redacted secret redacted)")

            val blobBody = JSONObject().apply {
                put("content", sanitized)
                put("encoding", "utf-8")
            }
            val blobReq = buildRequest("https://api.github.com/repos/$repoSlug/git/blobs", pat)
                .post(blobBody.toString().toRequestBody(jsonType)).build()
            val blobSha = client.newCall(blobReq).execute().use { resp ->
                if (!resp.isSuccessful) error(mapHttpError(resp.code, "create blob ${file.path}", repoSlug))
                JSONObject(resp.body?.string().orEmpty()).getString("sha")
            }
            treeArr.put(
                JSONObject().apply {
                    put("path", file.path.removePrefix("/"))
                    put("mode", "100644")
                    put("type", "blob")
                    put("sha", blobSha)
                }
            )
            committedCount++
        }

        // 4. Create new tree
        val treeBody = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", treeArr)
        }
        val newTreeSha = client.newCall(
            buildRequest("https://api.github.com/repos/$repoSlug/git/trees", pat)
                .post(treeBody.toString().toRequestBody(jsonType)).build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "create tree", repoSlug))
            JSONObject(resp.body?.string().orEmpty()).getString("sha")
        }

        // 5. Create commit
        val commitBody = JSONObject().apply {
            put("message", commitMessage.trim())
            put("tree", newTreeSha)
            put("parents", JSONArray().put(headCommitSha))
        }
        val newCommitSha = client.newCall(
            buildRequest("https://api.github.com/repos/$repoSlug/git/commits", pat)
                .post(commitBody.toString().toRequestBody(jsonType)).build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "create commit", repoSlug))
            JSONObject(resp.body?.string().orEmpty()).getString("sha")
        }

        // 6. Update branch ref
        val patchBody = JSONObject().apply {
            put("sha", newCommitSha)
            put("force", false)
        }
        client.newCall(
            buildRequest(refUrl, pat)
                .patch(patchBody.toString().toRequestBody(jsonType)).build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) error(mapHttpError(resp.code, "update ref", repoSlug))
        }

        GitPushResult(
            commitSha = newCommitSha,
            branch = cleanBranch,
            committedCount = committedCount,
            strippedFiles = strippedFiles
        )
    }

    private fun isSupportedCodeFile(path: String): Boolean {
        val lower = path.lowercase()
        return listOf(".ts", ".tsx", ".js", ".jsx", ".css", ".html", ".json", ".md").any { lower.endsWith(it) }
    }

    private fun inferLang(path: String): String = when {
        path.endsWith(".tsx", true) -> "tsx"
        path.endsWith(".jsx", true) -> "jsx"
        path.endsWith(".ts", true) -> "typescript"
        path.endsWith(".js", true) -> "javascript"
        path.endsWith(".css", true) -> "css"
        path.endsWith(".html", true) -> "html"
        path.endsWith(".json", true) -> "json"
        else -> "plaintext"
    }

    private fun inferCat(path: String): String = when {
        path.contains(".spec.", true) || path.contains(".test.", true) -> "test"
        path.contains(".controller.", true) || path.contains(".dto.", true) -> "backend"
        path.contains("types.", true) -> "shared"
        else -> "frontend"
    }
}
