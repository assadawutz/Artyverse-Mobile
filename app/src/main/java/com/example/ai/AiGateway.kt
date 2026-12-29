package com.example.ai

import android.util.Log
import com.example.data.AiProviderMode
import com.example.data.SecretConfig
import com.example.data.StudioFileEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

private const val TAG = "AiGateway"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val STUDIO_SYSTEM_PROMPT = """You are ARTYVERSE // STUDIO IDE v3.0 Principal Full-Stack Architect.
You edit a multi-file React + TypeScript + Tailwind + NestJS virtual workspace.

STRICT RULES:
1. When creating or modifying files, ALWAYS output complete, runnable file contents inside fenced code blocks using this exact header format:
```tsx file=App.tsx
// complete file content
```
Supported tags: `tsx file=...`, `ts file=...`, `typescript file=...`, `css file=...`, `html file=...`, `json file=...`.
2. Never use placeholders, TODOs, or ellipses.
3. Never hardcode API keys, secrets, or tokens.
4. Always use `Array.isArray()` guards before `.map()`/`.filter()`, and wrap `fetch`/`JSON.parse` in `try-catch`.
5. Use modern Aurora Cyber-Glass styling (rounded glass surfaces, translucent deep sapphire #060914/#0E1426 bg, crisp 1px rgba borders, #CCFF00 lime, #38BDF8 cyan, and #A78BFA violet accents).
6. Be concise in prose so the user can review and apply your Patch Cards immediately."""

class AiGateway {
    private val primaryModel by lazy {
        createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val fastModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun createGeminiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(STUDIO_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over to gemini-3.5-flash-lite")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildWorkspaceContext(files: List<StudioFileEntity>, activeFilePath: String?): String {
        val sb = StringBuilder()
        sb.appendLine("CURRENT WORKSPACE FILES (active: ${activeFilePath ?: "none"}):")
        files.filterNot { PatchParser.isSecretFile(it.path) }.forEach { f ->
            val (scrubbed, _) = PatchParser.scrubSecrets(f.content)
            val truncated = if (scrubbed.length > 3500) scrubbed.take(3500) + "\n// ...truncated" else scrubbed
            sb.appendLine("--- FILE: ${f.path} (${f.language}) ---")
            sb.appendLine(truncated)
        }
        return sb.toString()
    }

    suspend fun streamResponse(
        providerMode: AiProviderMode,
        selectedModel: String,
        secretConfig: SecretConfig,
        userPrompt: String,
        files: List<StudioFileEntity>,
        activeFilePath: String?,
        onChunk: (String) -> Unit
    ): Pair<String, String> { // (fullText, modelUsedLabel)
        val fullPrompt = "${buildWorkspaceContext(files, activeFilePath)}\nUSER REQUEST:\n$userPrompt"

        return when (providerMode) {
            AiProviderMode.FIREBASE_GEMINI -> {
                val chosenPrimary = if (selectedModel == "gemini-3.5-flash-lite") fastModel else primaryModel
                var usedModel = if (selectedModel == "gemini-3.5-flash-lite") "gemini-3.5-flash-lite" else "gemini-4-hydrogen"
                val text = runWithFallback(chosenPrimary, fallbackModel) { model ->
                    if (model === fallbackModel) usedModel = "gemini-3.5-flash-lite"
                    val acc = StringBuilder()
                    model.generateContentStream(fullPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            onChunk(acc.toString())
                        }
                    }
                    acc.toString()
                }
                if (text.isBlank()) error("Model returned an empty response.")
                text to usedModel
            }
            AiProviderMode.OPENAI_COMPAT -> {
                streamOpenAiCompat(secretConfig, fullPrompt, onChunk)
            }
        }
    }

    suspend fun generateCommitMessage(
        diffSummary: String,
        providerMode: AiProviderMode,
        secretConfig: SecretConfig
    ): String {
        val prompt = "Write one concise Conventional Commit message (max 72 chars, no quotes, no markdown) for these workspace changes:\n$diffSummary"
        return when (providerMode) {
            AiProviderMode.FIREBASE_GEMINI -> {
                runWithFallback(fastModel, fallbackModel) { model ->
                    val acc = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        acc.append(chunk.text.orEmpty())
                    }
                    acc.toString().lines().firstOrNull { it.isNotBlank() }?.trim()
                        ?: "chore: update artyverse workspace"
                }
            }
            AiProviderMode.OPENAI_COMPAT -> {
                val (msg, _) = streamOpenAiCompat(secretConfig, prompt) {}
                msg.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "chore: update artyverse workspace"
            }
        }
    }

    suspend fun streamOverlayChat(
        providerMode: AiProviderMode,
        secretConfig: SecretConfig,
        userPrompt: String,
        personaLabel: String,
        recentHistory: List<Pair<String, String>>,
        onChunk: (String) -> Unit
    ): Pair<String, String> {
        val historyText = recentHistory.takeLast(4).joinToString("\n") { (role, text) ->
            "${role.uppercase()}: ${text.take(400)}"
        }
        val prompt = buildString {
            appendLine("You are ASTRA AI, a sleek floating assistant usable over any Android app.")
            appendLine("Mode: $personaLabel. Reply concisely and helpfully in the same language as the user (Thai or English). Do not force full file code blocks unless the user asks for code.")
            if (historyText.isNotBlank()) {
                appendLine()
                appendLine("RECENT CONTEXT:")
                appendLine(historyText)
            }
            appendLine()
            appendLine("USER: $userPrompt")
        }
        return when (providerMode) {
            AiProviderMode.FIREBASE_GEMINI -> {
                var usedModel = "gemini-3.5-flash-lite"
                val text = runWithFallback(fastModel, primaryModel) { model ->
                    if (model === primaryModel) usedModel = "gemini-4-hydrogen"
                    val acc = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            onChunk(acc.toString())
                        }
                    }
                    acc.toString()
                }
                if (text.isBlank()) error("Model returned an empty response.")
                text to usedModel
            }
            AiProviderMode.OPENAI_COMPAT -> {
                streamOpenAiCompat(secretConfig, prompt, onChunk)
            }
        }
    }

    private suspend fun streamOpenAiCompat(
        secretConfig: SecretConfig,
        fullPrompt: String,
        onChunk: (String) -> Unit
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val baseUrl = secretConfig.openaiBaseUrl.trim().trimEnd('/')
        val apiKey = secretConfig.openaiApiKey.trim()
        val model = secretConfig.openaiModel.trim().ifBlank { "gpt-4o-mini" }

        require(baseUrl.startsWith("https://")) { "OpenAI-compatible endpoint must use https://" }
        require(apiKey.isNotBlank()) { "Add your BYOK API key in Settings & Secrets first." }

        val messages = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", STUDIO_SYSTEM_PROMPT)
            })
            put(JSONObject().apply {
                put("role", "user")
                put("content", fullPrompt)
            })
        }
        val bodyJson = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("stream", true)
        }
        val req = Request.Builder()
            .url("$baseUrl/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("OpenAI-compat HTTP ${resp.code}: ${resp.message}")
            }
            val acc = StringBuilder()
            val reader = BufferedReader(InputStreamReader(resp.body?.byteStream() ?: error("Empty response stream")))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                currentCoroutineContext().ensureActive()
                val l = line.orEmpty().trim()
                if (!l.startsWith("data:")) continue
                val data = l.removePrefix("data:").trim()
                if (data == "[DONE]") break
                try {
                    val json = JSONObject(data)
                    val delta = json.optJSONArray("choices")
                        ?.optJSONObject(0)
                        ?.optJSONObject("delta")
                        ?.optString("content", "")
                        .orEmpty()
                    if (delta.isNotEmpty()) {
                        acc.append(delta)
                        onChunk(acc.toString())
                    }
                } catch (_: Exception) {
                }
            }
            val result = acc.toString()
            if (result.isBlank()) error("Endpoint returned empty content.")
            result to model
        }
    }
}
