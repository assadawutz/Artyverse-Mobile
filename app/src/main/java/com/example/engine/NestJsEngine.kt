package com.example.engine

import com.example.data.StudioFileEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DtoField(
    val name: String,
    val type: String,
    val optional: Boolean,
    val validators: List<String>
)

data class DtoSchema(
    val className: String,
    val fields: List<DtoField>
)

data class ParsedRoute(
    val id: String,
    val controllerName: String,
    val sourceFile: String,
    val method: String, // GET | POST | PATCH | DELETE
    val basePath: String, // e.g. api/users
    val subPath: String,  // e.g. :id or ""
    val fullPath: String, // e.g. /api/users/:id
    val handlerName: String,
    val requiresAuth: Boolean,
    val guardName: String?,
    val bodyDtoName: String?,
    val dtoSchema: DtoSchema?
)

data class SimulatedHttpResponse(
    val status: Int,
    val statusText: String,
    val latencyMs: Long,
    val headers: Map<String, String>,
    val bodyJson: String,
    val routeMatched: String,
    val guardTriggered: Boolean = false,
    val validationErrors: List<String> = emptyList(),
    val mutatedCollection: Pair<String, String>? = null
)

object NestJsEngine {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun parseDtos(files: List<StudioFileEntity>): Map<String, DtoSchema> {
        val schemas = mutableMapOf<String, DtoSchema>()
        val dtoFiles = files.filter {
            it.path.endsWith(".dto.ts", true) || it.content.contains("class-validator")
        }
        val classRegex = Regex("export\\s+class\\s+(\\w+)\\s*\\{([^}]*)\\}", RegexOption.DOT_MATCHES_ALL)
        val propRegex = Regex("((?:@\\w+\\([^)]*\\)\\s*)+)?(\\w+)(\\??)\\s*:\\s*([^;\\n]+)")
        val decRegex = Regex("@(\\w+)\\(([^)]*)\\)")

        for (file in dtoFiles) {
            classRegex.findAll(file.content).forEach { classMatch ->
                val className = classMatch.groupValues[1]
                val body = classMatch.groupValues[2]
                val fields = mutableListOf<DtoField>()

                body.lines().forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isBlank() || line.startsWith("//")) return@forEach
                    val m = propRegex.find(line) ?: return@forEach
                    val decBlock = m.groupValues[1]
                    val name = m.groupValues[2]
                    val optionalMark = m.groupValues[3] == "?"
                    val typeStr = m.groupValues[4].trim().removeSuffix(";")
                    val validators = decRegex.findAll(decBlock).map { it.groupValues[1] }.toList()
                    val isOptional = optionalMark || validators.any { it.equals("IsOptional", true) }
                    if (name.isNotBlank()) {
                        fields.add(
                            DtoField(
                                name = name,
                                type = typeStr,
                                optional = isOptional,
                                validators = validators
                            )
                        )
                    }
                }
                schemas[className] = DtoSchema(className = className, fields = fields)
            }
        }
        return schemas
    }

    fun parseRoutes(files: List<StudioFileEntity>): List<ParsedRoute> {
        val dtos = parseDtos(files)
        val routes = mutableListOf<ParsedRoute>()
        val controllerFiles = files.filter {
            it.path.endsWith(".controller.ts", true) || it.content.contains("@Controller")
        }
        val controllerRegex = Regex("@Controller\\(\\s*['\"]([^'\"]*)['\"]\\s*\\)")
        val classNameRegex = Regex("export\\s+class\\s+(\\w+)")
        val routeMethodRegex = Regex(
            "@(Get|Post|Patch|Delete)\\(\\s*(?:['\"]([^'\"]*)['\"])?\\s*\\)((?:\\s*@\\w+(?:\\([^)]*\\))?)*)\\s+(\\w+)\\s*\\(((?:[^()]|\\([^)]*\\))*)\\)",
            RegexOption.MULTILINE
        )
        val guardRegex = Regex("@UseGuards\\(\\s*['\"]?(\\w+)['\"]?\\s*\\)")
        val bodyDtoRegex = Regex("@Body\\([^)]*\\)\\s*\\w+\\s*:\\s*(\\w+)")

        for (file in controllerFiles) {
            val baseRaw = controllerRegex.find(file.content)?.groupValues?.getOrNull(1) ?: ""
            val basePath = baseRaw.trim('/').ifBlank { file.path.substringBefore('.').lowercase() }
            val classMatch = classNameRegex.find(file.content)
            val controllerName = classMatch?.groupValues?.getOrNull(1)
                ?: file.path.substringBeforeLast('.')
            val classHeader = classMatch?.let { file.content.substring(0, it.range.first) }.orEmpty()
            val classGuard = guardRegex.find(classHeader)?.groupValues?.getOrNull(1)

            routeMethodRegex.findAll(file.content).forEach { m ->
                val verb = m.groupValues[1].uppercase()
                val subPath = m.groupValues[2].trim('/')
                val middle = m.groupValues[3]
                val handlerName = m.groupValues[4]
                val params = m.groupValues[5]

                val guardMatch = guardRegex.find(middle)?.groupValues?.getOrNull(1) ?: classGuard
                val bodyDto = bodyDtoRegex.find(params)?.groupValues?.getOrNull(1)
                val fullPath = buildString {
                    append('/')
                    append(basePath)
                    if (subPath.isNotBlank()) {
                        append('/')
                        append(subPath)
                    }
                }
                routes.add(
                    ParsedRoute(
                        id = "${verb}_${fullPath}_${handlerName}",
                        controllerName = controllerName,
                        sourceFile = file.path,
                        method = verb,
                        basePath = basePath,
                        subPath = subPath,
                        fullPath = fullPath,
                        handlerName = handlerName,
                        requiresAuth = guardMatch != null,
                        guardName = guardMatch,
                        bodyDtoName = bodyDto,
                        dtoSchema = bodyDto?.let { dtos[it] }
                    )
                )
            }
        }
        return routes
    }

    fun validateDto(schema: DtoSchema, payload: JSONObject, partial: Boolean = false): List<String> {
        val errors = mutableListOf<String>()
        for (field in schema.fields) {
            val keyPresent = payload.has(field.name)
            val hasValue = keyPresent && !payload.isNull(field.name)
            val rawValue = if (hasValue) payload.opt(field.name) else null

            if (partial && !keyPresent) {
                continue
            }

            if (!hasValue || (rawValue is String && rawValue.isBlank() && !field.optional)) {
                if (!field.optional) {
                    errors.add("${field.name} should not be empty (${field.validators.joinToString(", ").ifBlank { "required" }})")
                }
                continue
            }

            if (rawValue == null) continue

            for (v in field.validators) {
                when (v) {
                    "IsString" -> if (rawValue !is String) errors.add("${field.name} must be a string")
                    "IsEmail" -> {
                        val s = rawValue.toString()
                        if (!EMAIL_REGEX.matches(s)) errors.add("${field.name} must be an email")
                    }
                    "IsNumber", "IsInt" -> if (rawValue !is Number) errors.add("${field.name} must be a number")
                    "IsBoolean" -> if (rawValue !is Boolean) errors.add("${field.name} must be a boolean")
                    "IsNotEmpty" -> if (rawValue.toString().isBlank()) errors.add("${field.name} should not be empty")
                }
            }
        }
        return errors
    }

    fun execute(
        method: String,
        rawUrl: String,
        bodyText: String?,
        bearerToken: String?,
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): SimulatedHttpResponse {
        val start = System.nanoTime()
        val verb = method.uppercase()
        val cleanPath = rawUrl.substringBefore('?').trim('/')
        val queryString = rawUrl.substringAfter('?', "")

        val routes = parseRoutes(files)
        val matchedRoute = matchRoute(routes, verb, "/$cleanPath")

        // Determine collection key (e.g. "api/users") and optional item id
        val segments = cleanPath.split('/').filter { it.isNotBlank() }
        val (collectionKey, itemId) = when {
            segments.size >= 3 && segments[0] == "api" -> "${segments[0]}/${segments[1]}" to segments[2]
            segments.size == 2 && segments[0] == "api" -> "${segments[0]}/${segments[1]}" to null
            segments.size >= 2 -> segments[0] to segments[1]
            segments.size == 1 -> "api/${segments[0]}" to null
            else -> cleanPath to null
        }

        val headers = linkedMapOf(
            "content-type" to "application/json; charset=utf-8",
            "x-powered-by" to "ARTYVERSE-NestSim/3.0",
            "x-route-handler" to (matchedRoute?.let { "${it.controllerName}.${it.handlerName}" } ?: "FallbackMockHandler")
        )

        // Check Auth Guard if route requires it
        if (matchedRoute?.requiresAuth == true) {
            val validBearer = !bearerToken.isNullOrBlank() &&
                (bearerToken.startsWith("Bearer ", ignoreCase = true) || bearerToken.length >= 6)
            if (!validBearer) {
                val err = JSONObject().apply {
                    put("statusCode", 401)
                    put("error", "Unauthorized")
                    put("message", "${matchedRoute.guardName ?: "JwtAuthGuard"} blocked request: missing Bearer token")
                }
                return SimulatedHttpResponse(
                    status = 401,
                    statusText = "Unauthorized",
                    latencyMs = elapsedMs(start),
                    headers = headers + ("www-authenticate" to "Bearer realm=\"artyverse\""),
                    bodyJson = err.toString(2),
                    routeMatched = matchedRoute.fullPath,
                    guardTriggered = true
                )
            }
        }

        // Load collection array safely
        val rawCollection = mockDb[collectionKey]
        val list = try {
            if (rawCollection.isNullOrBlank()) JSONArray() else JSONArray(rawCollection)
        } catch (_: Exception) {
            JSONArray()
        }

        // Filter query helper
        val queryParams = parseQuery(queryString)

        val response = when (verb) {
            "GET" -> {
                if (itemId != null) {
                    val found = findRecord(list, itemId)
                    if (found == null) {
                        jsonError(404, "Not Found", "Record '$itemId' not found in $collectionKey", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)
                    } else {
                        SimulatedHttpResponse(
                            status = 200,
                            statusText = "OK",
                            latencyMs = elapsedMs(start),
                            headers = headers,
                            bodyJson = found.toString(2),
                            routeMatched = matchedRoute?.fullPath ?: "/$cleanPath"
                        )
                    }
                } else {
                    val filtered = if (queryParams.isEmpty()) list else filterByQuery(list, queryParams)
                    SimulatedHttpResponse(
                        status = 200,
                        statusText = "OK",
                        latencyMs = elapsedMs(start),
                        headers = headers,
                        bodyJson = filtered.toString(2),
                        routeMatched = matchedRoute?.fullPath ?: "/$cleanPath"
                    )
                }
            }
            "POST" -> {
                val payload = parseBodyJson(bodyText)
                    ?: return jsonError(400, "Bad Request", "Request body must be valid JSON", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)

                val dtoErrors = matchedRoute?.dtoSchema?.let { validateDto(it, payload) }.orEmpty()
                if (dtoErrors.isNotEmpty()) {
                    val err = JSONObject().apply {
                        put("statusCode", 400)
                        put("error", "Bad Request")
                        put("message", JSONArray(dtoErrors))
                    }
                    return SimulatedHttpResponse(
                        status = 400,
                        statusText = "Bad Request",
                        latencyMs = elapsedMs(start),
                        headers = headers,
                        bodyJson = err.toString(2),
                        routeMatched = matchedRoute?.fullPath ?: "/$cleanPath",
                        validationErrors = dtoErrors
                    )
                }
                if (!payload.has("id") || payload.optString("id").isBlank()) {
                    val prefix = collectionKey.substringAfterLast('/').take(1).ifBlank { "r" }
                    payload.put("id", "${prefix}_${UUID.randomUUID().toString().take(6)}")
                }
                if (collectionKey == "api/users" && !payload.has("status")) {
                    payload.put("status", "active")
                }
                if (collectionKey == "api/tasks" && !payload.has("done")) {
                    payload.put("done", false)
                }
                list.put(payload)
                SimulatedHttpResponse(
                    status = 201,
                    statusText = "Created",
                    latencyMs = elapsedMs(start),
                    headers = headers,
                    bodyJson = payload.toString(2),
                    routeMatched = matchedRoute?.fullPath ?: "/$cleanPath",
                    mutatedCollection = collectionKey to list.toString(2)
                )
            }
            "PATCH", "PUT" -> {
                if (itemId == null) {
                    return jsonError(400, "Bad Request", "PATCH requires :id path segment", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)
                }
                val payload = parseBodyJson(bodyText)
                    ?: return jsonError(400, "Bad Request", "Request body must be valid JSON", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)

                val dtoErrors = matchedRoute?.dtoSchema?.let { validateDto(it, payload, partial = true) }.orEmpty()
                if (dtoErrors.isNotEmpty()) {
                    val err = JSONObject().apply {
                        put("statusCode", 400)
                        put("error", "Bad Request")
                        put("message", JSONArray(dtoErrors))
                    }
                    return SimulatedHttpResponse(
                        status = 400,
                        statusText = "Bad Request",
                        latencyMs = elapsedMs(start),
                        headers = headers,
                        bodyJson = err.toString(2),
                        routeMatched = matchedRoute?.fullPath ?: "/$cleanPath",
                        validationErrors = dtoErrors
                    )
                }

                val idx = findRecordIndex(list, itemId)
                if (idx < 0) {
                    return jsonError(404, "Not Found", "Record '$itemId' not found in $collectionKey", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)
                }
                val existing = list.getJSONObject(idx)
                val keys = payload.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (k != "id") existing.put(k, payload.get(k))
                }
                list.put(idx, existing)
                SimulatedHttpResponse(
                    status = 200,
                    statusText = "OK",
                    latencyMs = elapsedMs(start),
                    headers = headers,
                    bodyJson = existing.toString(2),
                    routeMatched = matchedRoute?.fullPath ?: "/$cleanPath",
                    mutatedCollection = collectionKey to list.toString(2)
                )
            }
            "DELETE" -> {
                if (itemId == null) {
                    return jsonError(400, "Bad Request", "DELETE requires :id path segment", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)
                }
                val idx = findRecordIndex(list, itemId)
                if (idx < 0) {
                    return jsonError(404, "Not Found", "Record '$itemId' not found in $collectionKey", headers, matchedRoute?.fullPath ?: "/$cleanPath", start)
                }
                val removed = list.getJSONObject(idx)
                val next = JSONArray()
                for (i in 0 until list.length()) {
                    if (i != idx) next.put(list.get(i))
                }
                val resp = JSONObject().apply {
                    put("deleted", true)
                    put("id", itemId)
                    put("previous", removed)
                }
                SimulatedHttpResponse(
                    status = 200,
                    statusText = "OK",
                    latencyMs = elapsedMs(start),
                    headers = headers,
                    bodyJson = resp.toString(2),
                    routeMatched = matchedRoute?.fullPath ?: "/$cleanPath",
                    mutatedCollection = collectionKey to next.toString(2)
                )
            }
            else -> jsonError(405, "Method Not Allowed", "Unsupported method $verb", headers, "/$cleanPath", start)
        }
        return response
    }

    private fun matchRoute(routes: List<ParsedRoute>, method: String, path: String): ParsedRoute? {
        val norm = path.trim('/').split('/').filter { it.isNotBlank() }
        return routes.firstOrNull { route ->
            if (!route.method.equals(method, true)) return@firstOrNull false
            val rSegs = route.fullPath.trim('/').split('/').filter { it.isNotBlank() }
            if (rSegs.size != norm.size) return@firstOrNull false
            rSegs.zip(norm).all { (pattern, actual) -> pattern.startsWith(":") || pattern == actual }
        }
    }

    private fun parseBodyJson(raw: String?): JSONObject? {
        if (raw.isNullOrBlank()) return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQuery(qs: String): Map<String, String> {
        if (qs.isBlank()) return emptyMap()
        return qs.split('&').mapNotNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.isNotEmpty() && parts[0].isNotBlank()) {
                parts[0] to (parts.getOrNull(1) ?: "")
            } else null
        }.toMap()
    }

    private fun filterByQuery(list: JSONArray, query: Map<String, String>): JSONArray {
        val out = JSONArray()
        for (i in 0 until list.length()) {
            val obj = list.optJSONObject(i) ?: continue
            val matches = query.all { (k, v) -> obj.optString(k, "").equals(v, ignoreCase = true) }
            if (matches) out.put(obj)
        }
        return out
    }

    private fun findRecordIndex(list: JSONArray, id: String): Int {
        for (i in 0 until list.length()) {
            val obj = list.optJSONObject(i) ?: continue
            if (obj.optString("id") == id) return i
        }
        return -1
    }

    private fun findRecord(list: JSONArray, id: String): JSONObject? {
        val idx = findRecordIndex(list, id)
        return if (idx >= 0) list.optJSONObject(idx) else null
    }

    private fun jsonError(
        status: Int,
        statusText: String,
        message: String,
        headers: Map<String, String>,
        route: String,
        startNano: Long
    ): SimulatedHttpResponse {
        val obj = JSONObject().apply {
            put("statusCode", status)
            put("error", statusText)
            put("message", message)
        }
        return SimulatedHttpResponse(
            status = status,
            statusText = statusText,
            latencyMs = elapsedMs(startNano),
            headers = headers,
            bodyJson = obj.toString(2),
            routeMatched = route
        )
    }

    private fun elapsedMs(startNano: Long): Long =
        ((System.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(2L)
}
