package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.ai.PatchParser
import com.example.engine.SandboxBuilder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportManager {
    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun exportStandaloneHtml(
        context: Context,
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): File {
        val html = SandboxBuilder.buildHtmlDocument(files, mockDb, offlineCacheEnabled = true)
        val outFile = File(exportDir(context), "artyverse_standalone.html")
        outFile.writeText(html)
        return outFile
    }

    fun exportProjectZip(
        context: Context,
        projectName: String,
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): File {
        val outFile = File(exportDir(context), "artyverse_project.zip")
        val bareDeps = SandboxBuilder.extractBarePackages(files)
        val extraDepsJson = bareDeps.joinToString(",\n    ") { "\"$it\": \"latest\"" }
        val packageJson = """{
  "name": "${projectName.lowercase().replace(Regex("[^a-z0-9-]"), "-")}",
  "private": true,
  "version": "3.0.0",
  "type": "module",
  "scripts": {
    "dev": "vite",
    "build": "tsc && vite build",
    "preview": "vite preview"
  },
  "dependencies": {
    "react": "^18.3.1",
    "react-dom": "^18.3.1"${if (extraDepsJson.isNotBlank()) ",\n    $extraDepsJson" else ""}
  },
  "devDependencies": {
    "@types/react": "^18.3.1",
    "@types/react-dom": "^18.3.1",
    "@vitejs/plugin-react": "^4.3.1",
    "typescript": "^5.6.2",
    "vite": "^5.4.0"
  }
}"""
        val viteConfig = """import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
export default defineConfig({ plugins: [react()] });
"""
        val tsConfig = """{
  "compilerOptions": {
    "target": "ES2022",
    "lib": ["ES2022", "DOM", "DOM.Iterable"],
    "module": "ESNext",
    "moduleResolution": "bundler",
    "jsx": "react-jsx",
    "strict": true,
    "noEmit": true
  },
  "include": ["src", "."]
}"""
        val readme = """# $projectName

Exported from **ARTYVERSE // STUDIO IDE v3.0**.
Secrets, API keys, and `.env*` files have been automatically stripped from this archive.

## Quickstart
```bash
npm install
npm run dev
```
"""
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun putText(name: String, content: String) {
                val (clean, _) = PatchParser.scrubSecrets(content)
                zos.putNextEntry(ZipEntry(name))
                zos.write(clean.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            putText("package.json", packageJson)
            putText("vite.config.ts", viteConfig)
            putText("tsconfig.json", tsConfig)
            putText("README.md", readme)
            putText("mockDb.json", JSONObject(mockDb as Map<*, *>).toString(2))
            files.filterNot { PatchParser.isSecretFile(it.path) }.forEach { f ->
                putText(f.path, f.content)
            }
        }
        return outFile
    }

    // Secrets are explicitly excluded from workspace JSON backups
    fun buildWorkspaceJson(
        project: ProjectEntity,
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): String {
        val filesArr = JSONArray()
        files.filterNot { PatchParser.isSecretFile(it.path) }.forEach { f ->
            val (cleanContent, _) = PatchParser.scrubSecrets(f.content)
            filesArr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("path", f.path)
                    put("language", f.language)
                    put("category", f.category)
                    put("content", cleanContent)
                }
            )
        }
        val dbObj = JSONObject()
        mockDb.forEach { (k, v) ->
            val parsed = try { JSONArray(v) } catch (_: Exception) { JSONArray() }
            dbObj.put(k, parsed)
        }
        return JSONObject().apply {
            put("schemaVersion", STUDIO_SCHEMA_VERSION)
            put("dbName", STUDIO_DB_NAME)
            put("projectName", project.name)
            put("defaultModel", project.activeModel)
            put("secretsIncluded", false)
            put("mockDb", dbObj)
            put("files", filesArr)
        }.toString(2)
    }

    fun exportWorkspaceJsonFile(
        context: Context,
        project: ProjectEntity,
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): File {
        val outFile = File(exportDir(context), "artyverse_workspace_v3.json")
        outFile.writeText(buildWorkspaceJson(project, files, mockDb))
        return outFile
    }

    fun parseWorkspaceBackup(rawJson: String): Pair<List<StudioFileEntity>, Map<String, String>> {
        val root = JSONObject(rawJson)
        val version = root.optString("schemaVersion", "")
        require(version.isNotBlank()) { "Missing schemaVersion field in workspace JSON" }

        val filesArr = root.optJSONArray("files")
            ?: error("Missing or invalid 'files' array in backup")

        val files = buildList {
            for (i in 0 until filesArr.length()) {
                val o = filesArr.optJSONObject(i) ?: continue
                val path = o.optString("path", "").trim()
                if (path.isBlank() || PatchParser.isSecretFile(path)) continue
                val (clean, _) = PatchParser.scrubSecrets(o.optString("content", ""))
                add(
                    StudioFileEntity(
                        id = o.optString("id", "file_${UUID.randomUUID().toString().take(8)}"),
                        path = path,
                        language = o.optString("language", StudioRepository.inferLanguage(path)),
                        category = o.optString("category", StudioRepository.inferCategory(path)),
                        content = clean
                    )
                )
            }
        }
        require(files.isNotEmpty()) { "Backup contains zero valid workspace files" }

        val dbMap = linkedMapOf<String, String>()
        val dbObj = root.optJSONObject("mockDb")
        if (dbObj != null) {
            val keys = dbObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = dbObj.optJSONArray(k) ?: JSONArray()
                dbMap[k] = arr.toString(2)
            }
        }
        return files to dbMap
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
