package com.example.ai

import com.example.data.CodePatch
import com.example.data.PatchStatus
import com.example.data.StudioFileEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DiffLine(
    val type: DiffType,
    val lineNumber: String,
    val text: String
)

enum class DiffType { CONTEXT, ADD, REMOVE }

object PatchParser {
    // Matches ```tsx file=App.tsx  OR  ```typescript path=users.dto.ts
    private val FENCE_REGEX = Regex(
        """```([a-zA-Z0-9_+-]+)\s+(?:file|path)=["']?([^\s"'`]+)["']?\s*\n([\s\S]*?)```"""
    )

    private val SECRET_PATTERNS = listOf(
        Regex("""ghp_[A-Za-z0-9]{20,}"""),
        Regex("""github_pat_[A-Za-z0-9_]{20,}"""),
        Regex("""sk-[A-Za-z0-9\-_]{20,}"""),
        Regex("""AIza[0-9A-Za-z\-_]{30,}""")
    )

    fun extractPatches(markdown: String, existingFiles: List<StudioFileEntity>): List<CodePatch> {
        val byPath = existingFiles.associateBy { it.path.lowercase() }
        val patches = mutableListOf<CodePatch>()
        FENCE_REGEX.findAll(markdown).forEach { match ->
            val lang = match.groupValues[1].trim().lowercase()
            val rawPath = match.groupValues[2].trim().removePrefix("./")
            if (rawPath.isBlank()) return@forEach
            val rawContent = match.groupValues[3].trimEnd()
            val (sanitized, strippedCount) = scrubSecrets(rawContent)
            val existing = byPath[rawPath.lowercase()]
            patches.add(
                CodePatch(
                    id = "patch_${UUID.randomUUID().toString().take(8)}",
                    filePath = existing?.path ?: rawPath,
                    language = lang,
                    newContent = sanitized,
                    oldContent = existing?.content,
                    status = PatchStatus.PENDING,
                    secretStrippedCount = strippedCount
                )
            )
        }
        return patches
    }

    fun scrubSecrets(content: String): Pair<String, Int> {
        var result = content
        var count = 0
        for (pattern in SECRET_PATTERNS) {
            val matches = pattern.findAll(result).count()
            if (matches > 0) {
                count += matches
                result = pattern.replace(result, "[REDACTED_SECRET]")
            }
        }
        return result to count
    }

    fun isSecretFile(path: String): Boolean {
        val name = path.substringAfterLast('/').lowercase()
        return name == ".env" || name.startsWith(".env.") || name.endsWith(".pem") ||
            name.endsWith(".key") || name.endsWith(".keystore") || name.endsWith(".jks")
    }

    fun computeUnifiedDiff(oldText: String?, newText: String): List<DiffLine> {
        val oldLines = (oldText ?: "").lines()
        val newLines = newText.lines()
        val out = mutableListOf<DiffLine>()
        val maxLen = maxOf(oldLines.size, newLines.size)
        var oldIdx = 0
        var newIdx = 0

        if (oldText == null) {
            newLines.forEachIndexed { idx, line ->
                out.add(DiffLine(DiffType.ADD, "+${idx + 1}", line))
            }
            return out
        }

        // Fast line-by-line diff with simple resync window
        while (oldIdx < oldLines.size || newIdx < newLines.size) {
            val o = oldLines.getOrNull(oldIdx)
            val n = newLines.getOrNull(newIdx)
            when {
                o == n && o != null -> {
                    out.add(DiffLine(DiffType.CONTEXT, "${newIdx + 1}", o))
                    oldIdx++
                    newIdx++
                }
                o != null && n != null && newLines.subList(newIdx, minOf(newIdx + 4, newLines.size)).contains(o) -> {
                    out.add(DiffLine(DiffType.ADD, "+${newIdx + 1}", n))
                    newIdx++
                }
                o != null && n != null && oldLines.subList(oldIdx, minOf(oldIdx + 4, oldLines.size)).contains(n) -> {
                    out.add(DiffLine(DiffType.REMOVE, "-${oldIdx + 1}", o))
                    oldIdx++
                }
                else -> {
                    if (o != null) {
                        out.add(DiffLine(DiffType.REMOVE, "-${oldIdx + 1}", o))
                        oldIdx++
                    }
                    if (n != null) {
                        out.add(DiffLine(DiffType.ADD, "+${newIdx + 1}", n))
                        newIdx++
                    }
                }
            }
            if (out.size > maxLen * 3 + 40) break
        }
        return out
    }

    fun patchesToJson(patches: List<CodePatch>): String {
        val arr = JSONArray()
        patches.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("filePath", p.filePath)
                    put("language", p.language)
                    put("newContent", p.newContent)
                    put("oldContent", p.oldContent ?: JSONObject.NULL)
                    put("status", p.status.name)
                    put("snapshotId", p.snapshotId ?: JSONObject.NULL)
                    put("secretStrippedCount", p.secretStrippedCount)
                }
            )
        }
        return arr.toString()
    }

    fun patchesFromJson(raw: String): List<CodePatch> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CodePatch(
                            id = o.optString("id"),
                            filePath = o.optString("filePath"),
                            language = o.optString("language", "typescript"),
                            newContent = o.optString("newContent"),
                            oldContent = o.optString("oldContent").takeIf { it.isNotBlank() && it != "null" },
                            status = runCatching { PatchStatus.valueOf(o.optString("status")) }.getOrDefault(PatchStatus.PENDING),
                            snapshotId = o.optString("snapshotId").takeIf { it.isNotBlank() && it != "null" },
                            secretStrippedCount = o.optInt("secretStrippedCount", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
