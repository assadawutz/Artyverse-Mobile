package com.example.engine

import com.example.ai.PatchParser
import com.example.data.StudioFileEntity
import org.json.JSONArray
import org.json.JSONObject

enum class TestSuiteCategory(val label: String) {
    ALL("ALL"),
    REACT("REACT"),
    NESTJS("NESTJS"),
    CUSTOM("SPEC")
}

enum class TestStatus {
    PASS,
    FAIL,
    SKIP
}

data class TestCaseResult(
    val id: String,
    val suiteName: String,
    val name: String,
    val category: TestSuiteCategory,
    val status: TestStatus,
    val durationMs: Long,
    val assertionDetail: String,
    val sourceFile: String,
    val failureTrace: String = "",
    val isJsRuntime: Boolean = false
)

data class TestRunSummary(
    val results: List<TestCaseResult> = emptyList(),
    val totalDurationMs: Long = 0L,
    val ranAtMs: Long = 0L
) {
    val passedCount: Int get() = results.count { it.status == TestStatus.PASS }
    val failedCount: Int get() = results.count { it.status == TestStatus.FAIL }
    val skippedCount: Int get() = results.count { it.status == TestStatus.SKIP }
    val totalCount: Int get() = results.size
    val passRate: Float get() = if (totalCount == 0) 0f else passedCount.toFloat() / totalCount.toFloat()
}

object TestRunnerEngine {

    fun runAllSuites(
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>,
        filter: TestSuiteCategory = TestSuiteCategory.ALL
    ): TestRunSummary {
        val suiteStart = System.nanoTime()
        val results = mutableListOf<TestCaseResult>()

        if (filter == TestSuiteCategory.ALL || filter == TestSuiteCategory.REACT) {
            results.addAll(runReactComponentTests(files))
        }
        if (filter == TestSuiteCategory.ALL || filter == TestSuiteCategory.NESTJS) {
            results.addAll(runNestJsIntegrationTests(files, mockDb))
        }
        if (filter == TestSuiteCategory.ALL || filter == TestSuiteCategory.CUSTOM) {
            results.addAll(runCustomSpecTests(files, mockDb))
        }

        val totalMs = ((System.nanoTime() - suiteStart) / 1_000_000L).coerceAtLeast(1L)
        return TestRunSummary(
            results = results,
            totalDurationMs = totalMs,
            ranAtMs = System.currentTimeMillis()
        )
    }

    private fun runReactComponentTests(files: List<StudioFileEntity>): List<TestCaseResult> {
        val out = mutableListOf<TestCaseResult>()
        val componentFiles = files.filter {
            it.path.endsWith(".tsx", true) || it.path.endsWith(".jsx", true)
        }
        val appFile = componentFiles.firstOrNull { it.path.contains("App.", true) }
            ?: componentFiles.firstOrNull()

        // 1. Entry component exists & exports default
        out.add(timedTest("rc_export", "React Unit", "exports a valid default root component", TestSuiteCategory.REACT, appFile?.path ?: "App.tsx") {
            requireNotNull(appFile) { "No .tsx/.jsx component file found in Virtual FS." }
            val hasExport = appFile.content.contains("export default")
            if (!hasExport) fail("Missing `export default` declaration in ${appFile.path}.")
            "Found default export in ${appFile.path} (${appFile.content.lines().size} lines)"
        })

        // 2. Bracket/JSX delimiter balance check across all TSX/TS files
        for (file in componentFiles) {
            out.add(timedTest("rc_balance_${file.id}", "React Unit", "parses balanced delimiters in ${file.path}", TestSuiteCategory.REACT, file.path) {
                val issue = checkDelimiterBalance(file.content)
                if (issue != null) fail(issue)
                "Braces {}, parens (), and brackets [] are balanced"
            })
        }

        // 3. Array.isArray defensive guard before .map / .filter
        if (appFile != null) {
            out.add(timedTest("rc_array_guard", "React Unit", "guards async arrays with Array.isArray() before render", TestSuiteCategory.REACT, appFile.path) {
                val usesMap = appFile.content.contains(".map(")
                val hasGuard = appFile.content.contains("Array.isArray(")
                if (usesMap && !hasGuard) {
                    fail("${appFile.path} calls .map() without Array.isArray() defensive guard.")
                }
                if (usesMap) "Verified Array.isArray() guard protects list rendering" else "No unchecked .map() calls found"
            })

            // 4. Error handling around fetch / JSON parsing
            out.add(timedTest("rc_try_catch", "React Integration", "wraps fetch('/api/...') calls in try/catch with error state", TestSuiteCategory.REACT, appFile.path) {
                val hasFetch = appFile.content.contains("fetch(")
                val hasTryCatch = appFile.content.contains("try {") && appFile.content.contains("catch")
                if (hasFetch && !hasTryCatch) {
                    fail("${appFile.path} executes fetch() without try/catch error handling.")
                }
                val hasErrorState = appFile.content.contains("setError") || appFile.content.contains("error &&")
                if (hasFetch && !hasErrorState) {
                    fail("${appFile.path} catches errors without rendering an error state banner.")
                }
                "Async API calls protected with try/catch and user-visible error banner"
            })

            // 5. Strict TypeScript hygiene (no explicit ': any')
            out.add(timedTest("rc_strict_ts", "React Unit", "contains zero explicit `any` type annotations", TestSuiteCategory.REACT, appFile.path) {
                val anyMatches = Regex(""":\s*any\b|\bas\s+any\b""").findAll(appFile.content).count()
                if (anyMatches > 0) {
                    fail("Detected $anyMatches explicit `any` usage(s) in ${appFile.path}.")
                }
                "Zero explicit `any` annotations across ${appFile.path}"
            })

            // 6. Relative imports resolve in Virtual FS
            out.add(timedTest("rc_imports", "React Integration", "resolves all local relative imports in Virtual FS", TestSuiteCategory.REACT, appFile.path) {
                val relRegex = Regex("""from\s+['"](\./[^'"]+)['"]""")
                val vfsPaths = files.map { it.path }.toSet()
                val missing = mutableListOf<String>()
                relRegex.findAll(appFile.content).forEach { m ->
                    val target = m.groupValues[1].removePrefix("./")
                    val resolved = listOf(target, "$target.ts", "$target.tsx", "$target.js", "$target.jsx")
                        .any { it in vfsPaths }
                    if (!resolved) missing.add("./$target")
                }
                if (missing.isNotEmpty()) fail("Unresolved imports: ${missing.joinToString(", ")}")
                "All local relative imports verified against Virtual FS"
            })

            // 7. Secret hygiene check
            out.add(timedTest("rc_secrets", "Security", "contains zero hardcoded API keys or tokens", TestSuiteCategory.REACT, appFile.path) {
                val (_, stripped) = PatchParser.scrubSecrets(appFile.content)
                if (stripped > 0) fail("Detected $stripped hardcoded secret pattern(s) in ${appFile.path}!")
                "Zero leaked credentials detected"
            })

            // 8. Swiss Zero-Radius & Tailwind root mount check
            out.add(timedTest("rc_index_mount", "React Integration", "matches index.html #root mount container", TestSuiteCategory.REACT, "index.html") {
                val indexHtml = files.firstOrNull { it.path.equals("index.html", true) }
                    ?: fail("Missing index.html entry file in Virtual FS.")
                if (!indexHtml.content.contains("id=\"root\"") && !indexHtml.content.contains("id='root'")) {
                    fail("index.html is missing <div id=\"root\"></div> mount container.")
                }
                "Verified #root DOM container ready for ReactDOM.createRoot()"
            })
        }

        // 9. Verify shared types.ts defines interfaces cleanly
        val typesFile = files.firstOrNull { it.path.equals("types.ts", true) }
        if (typesFile != null) {
            out.add(timedTest("rc_types", "TypeScript Unit", "defines strict exported interfaces in types.ts", TestSuiteCategory.REACT, typesFile.path) {
                val count = Regex("""export\s+(interface|type)\s+\w+""").findAll(typesFile.content).count()
                if (count == 0) fail("types.ts has no exported interfaces or type aliases.")
                "Verified $count exported TypeScript definitions"
            })
        }

        return out
    }

    private fun runNestJsIntegrationTests(
        files: List<StudioFileEntity>,
        liveMockDb: Map<String, String>
    ): List<TestCaseResult> {
        val out = mutableListOf<TestCaseResult>()
        val routes = NestJsEngine.parseRoutes(files)

        // Use an isolated clone of mockDb so tests never corrupt user records
        val isolatedDb = liveMockDb.toMutableMap()

        if (routes.isEmpty()) {
            out.add(
                TestCaseResult(
                    id = "nest_empty",
                    suiteName = "NestJS Integration",
                    name = "discovers @Controller routes",
                    category = TestSuiteCategory.NESTJS,
                    status = TestStatus.FAIL,
                    durationMs = 1L,
                    assertionDetail = "No NestJS controller routes parsed",
                    sourceFile = "users.controller.ts",
                    failureTrace = "Expected at least one @Controller() file with @Get/@Post/@Patch/@Delete decorators."
                )
            )
            return out
        }

        // 1. Route discovery check
        out.add(timedTest("nest_discover", "NestJS Integration", "discovers all @Controller routes and DTO schemas", TestSuiteCategory.NESTJS, routes.first().sourceFile) {
            val dtoCount = NestJsEngine.parseDtos(files).size
            "Parsed ${routes.size} route handler(s) and $dtoCount DTO schema(s)"
        })

        // Group by basePath for full CRUD lifecycle integration testing
        val byController = routes.groupBy { it.basePath }
        for ((basePath, ctrlRoutes) in byController) {
            val sampleSource = ctrlRoutes.first().sourceFile

            // GET collection
            val getAll = ctrlRoutes.firstOrNull { it.method == "GET" && it.subPath.isBlank() }
            if (getAll != null) {
                out.add(timedTest("nest_get_all_$basePath", "NestJS Integration", "GET /$basePath returns 200 JSON array", TestSuiteCategory.NESTJS, sampleSource) {
                    val res = NestJsEngine.execute("GET", "/$basePath", null, null, files, isolatedDb)
                    if (res.status != 200) fail("Expected 200 OK, got ${res.status} ${res.statusText}")
                    val arr = JSONArray(res.bodyJson)
                    "200 OK · ${res.latencyMs}ms · returned ${arr.length()} record(s)"
                })
            }

            // GET non-existent :id returns 404
            val getOne = ctrlRoutes.firstOrNull { it.method == "GET" && it.subPath.isNotBlank() }
            if (getOne != null) {
                out.add(timedTest("nest_get_404_$basePath", "NestJS Integration", "GET /$basePath/:missing returns 404 Not Found", TestSuiteCategory.NESTJS, sampleSource) {
                    val res = NestJsEngine.execute("GET", "/$basePath/__nonexistent_id__", null, null, files, isolatedDb)
                    if (res.status != 404) fail("Expected 404 Not Found, got ${res.status}")
                    "404 Not Found correctly returned in ${res.latencyMs}ms"
                })
            }

            // POST guarded route without Bearer JWT returns 401
            val postRoute = ctrlRoutes.firstOrNull { it.method == "POST" }
            if (postRoute != null && postRoute.requiresAuth) {
                out.add(timedTest("nest_post_401_$basePath", "NestJS Security", "POST /$basePath blocks unauthenticated request (401)", TestSuiteCategory.NESTJS, sampleSource) {
                    val res = NestJsEngine.execute("POST", "/$basePath", """{"name":"Anon","email":"a@b.co"}""", null, files, isolatedDb)
                    if (res.status != 401) fail("Expected 401 Unauthorized from ${postRoute.guardName}, got ${res.status}")
                    "401 Unauthorized enforced by ${postRoute.guardName ?: "AuthGuard"}"
                })
            }

            // POST invalid DTO returns 400
            if (postRoute?.dtoSchema != null) {
                out.add(timedTest("nest_post_400_$basePath", "NestJS DTO", "POST /$basePath rejects invalid ${postRoute.dtoSchema.className} (400)", TestSuiteCategory.NESTJS, sampleSource) {
                    val res = NestJsEngine.execute("POST", "/$basePath", """{"email":"not-an-email"}""", "Bearer test-jwt-token", files, isolatedDb)
                    if (res.status != 400) fail("Expected 400 Bad Request from DTO validation, got ${res.status}")
                    "400 Bad Request · ${res.validationErrors.size} validation error(s) caught"
                })
            }

            // Full CRUD round-trip: POST 201 -> PATCH 200 -> DELETE 200 -> GET 404
            if (postRoute != null) {
                out.add(timedTest("nest_crud_$basePath", "NestJS Integration", "CRUD round-trip POST→PATCH→DELETE on /$basePath", TestSuiteCategory.NESTJS, sampleSource) {
                    val validPayload = buildValidPayload(postRoute.dtoSchema)
                    val postRes = NestJsEngine.execute("POST", "/$basePath", validPayload.toString(), "Bearer test-jwt-token", files, isolatedDb)
                    if (postRes.status != 201) fail("POST expected 201, got ${postRes.status}: ${postRes.bodyJson}")
                    postRes.mutatedCollection?.let { (k, v) -> isolatedDb[k] = v }
                    val createdId = JSONObject(postRes.bodyJson).optString("id")
                    if (createdId.isBlank()) fail("POST 201 response missing generated id")

                    val patchRoute = ctrlRoutes.firstOrNull { it.method == "PATCH" }
                    if (patchRoute != null) {
                        val patchRes = NestJsEngine.execute("PATCH", "/$basePath/$createdId", """{"name":"Updated Runner"}""", "Bearer test-jwt-token", files, isolatedDb)
                        if (patchRes.status != 200) fail("PATCH expected 200, got ${patchRes.status}")
                        patchRes.mutatedCollection?.let { (k, v) -> isolatedDb[k] = v }
                    }

                    val deleteRoute = ctrlRoutes.firstOrNull { it.method == "DELETE" }
                    if (deleteRoute != null) {
                        val delRes = NestJsEngine.execute("DELETE", "/$basePath/$createdId", null, "Bearer test-jwt-token", files, isolatedDb)
                        if (delRes.status != 200) fail("DELETE expected 200, got ${delRes.status}")
                        delRes.mutatedCollection?.let { (k, v) -> isolatedDb[k] = v }

                        val verifyRes = NestJsEngine.execute("GET", "/$basePath/$createdId", null, null, files, isolatedDb)
                        if (verifyRes.status != 404) fail("Record $createdId still accessible after DELETE (status ${verifyRes.status})")
                    }
                    "Created ($createdId) → Updated → Deleted → Verified 404 (isolated DB)"
                })
            }
        }

        return out
    }

    private fun runCustomSpecTests(
        files: List<StudioFileEntity>,
        mockDb: Map<String, String>
    ): List<TestCaseResult> {
        val specFiles = files.filter {
            it.path.contains(".spec.", true) || it.path.contains(".test.", true)
        }
        if (specFiles.isEmpty()) return emptyList()

        val out = mutableListOf<TestCaseResult>()
        for (file in specFiles) {
            val matches = extractSpecTestBlocks(file.content)
            if (matches.isEmpty()) {
                out.add(
                    TestCaseResult(
                        id = "spec_${file.id}",
                        suiteName = file.path,
                        name = "parses spec definitions",
                        category = TestSuiteCategory.CUSTOM,
                        status = TestStatus.SKIP,
                        durationMs = 1L,
                        assertionDetail = "No it('...', () => {}) blocks found",
                        sourceFile = file.path
                    )
                )
                continue
            }
            matches.forEachIndexed { idx, (testTitle, body) ->
                out.add(timedTest("spec_${file.id}_$idx", file.path, testTitle, TestSuiteCategory.CUSTOM, file.path) {
                    // Evaluate lightweight expect() assertions deterministically
                    val balanced = checkDelimiterBalance(body)
                    if (balanced != null) fail("Syntax error in spec: $balanced")
                    val expectStatus = Regex("""expectStatus\(\s*['"](\w+)['"]\s*,\s*['"]([^'"]+)['"]\s*,\s*(\d{3})""").findAll(body)
                    var assertions = 0
                    for (e in expectStatus) {
                        assertions++
                        val verb = e.groupValues[1]
                        val url = e.groupValues[2]
                        val expectedCode = e.groupValues[3].toInt()
                        val bearer = if (expectedCode == 401) null else "Bearer spec-jwt"
                        val res = NestJsEngine.execute(verb, url, null, bearer, files, mockDb.toMutableMap())
                        if (res.status != expectedCode) {
                            fail("$verb $url expected HTTP $expectedCode, received ${res.status}")
                        }
                    }
                    val expectContains = Regex("""expectFileContains\(\s*['"]([^'"]+)['"]\s*,\s*['"]([^'"]+)['"]""").findAll(body)
                    for (e in expectContains) {
                        assertions++
                        val path = e.groupValues[1]
                        val needle = e.groupValues[2]
                        val target = files.firstOrNull { it.path.equals(path, true) }
                            ?: fail("Spec referenced missing file '$path'")
                        if (!target.content.contains(needle)) {
                            fail("Expected $path to contain \"$needle\"")
                        }
                    }
                    val expectCount = Regex("""expect\(""").findAll(body).count()
                    if (assertions > 0) "$assertions live assertion(s) passed" else "$expectCount assertion(s) parsed & syntax-verified"
                })
            }
        }
        return out
    }

    internal fun extractSpecTestBlocks(code: String): List<Pair<String, String>> {
        val headerRegex = Regex("""(?:it|test)\(\s*['"]([^'"]+)['"]\s*,\s*(?:async\s*)?\([^)]*\)\s*=>\s*\{""")
        val blocks = mutableListOf<Pair<String, String>>()
        var searchFrom = 0
        while (searchFrom < code.length) {
            val match = headerRegex.find(code, searchFrom) ?: break
            val title = match.groupValues[1]
            val bodyStart = match.range.last + 1
            var pos = bodyStart
            var depth = 1
            var inSingle = false
            var inDouble = false
            var inBacktick = false
            var escaped = false
            while (pos < code.length && depth > 0) {
                val c = code[pos]
                val next = code.getOrNull(pos + 1)
                if (escaped) {
                    escaped = false
                    pos++
                    continue
                }
                if (!inSingle && !inDouble && !inBacktick && c == '/' && next == '/') {
                    while (pos < code.length && code[pos] != '\n') pos++
                    continue
                }
                if (!inSingle && !inDouble && !inBacktick && c == '/' && next == '*') {
                    pos += 2
                    while (pos < code.length - 1 && !(code[pos] == '*' && code[pos + 1] == '/')) pos++
                    pos += 2
                    continue
                }
                if ((inSingle || inDouble || inBacktick) && c == '\\') {
                    escaped = true
                    pos++
                    continue
                }
                if (c == '\'' && !inDouble && !inBacktick) { inSingle = !inSingle; pos++; continue }
                if (c == '"' && !inSingle && !inBacktick) { inDouble = !inDouble; pos++; continue }
                if (c == '`' && !inSingle && !inDouble) { inBacktick = !inBacktick; pos++; continue }
                if (!inSingle && !inDouble && !inBacktick) {
                    if (c == '{') depth++
                    else if (c == '}') depth--
                }
                pos++
            }
            val bodyEnd = if (depth == 0) pos - 1 else pos
            blocks.add(title to code.substring(bodyStart, bodyEnd))
            searchFrom = pos
        }
        return blocks
    }

    private fun buildValidPayload(schema: DtoSchema?): JSONObject {
        val obj = JSONObject()
        if (schema == null) {
            obj.put("name", "Test Runner User")
            obj.put("email", "runner@artyverse.studio")
            return obj
        }
        schema.fields.forEach { f ->
            when {
                f.validators.contains("IsEmail") -> obj.put(f.name, "runner@artyverse.studio")
                f.validators.contains("IsBoolean") -> obj.put(f.name, false)
                f.validators.contains("IsNumber") || f.validators.contains("IsInt") -> obj.put(f.name, 42)
                f.name.equals("role", true) -> obj.put(f.name, "developer")
                f.name.equals("priority", true) -> obj.put(f.name, "P1")
                else -> obj.put(f.name, "Test ${f.name.replaceFirstChar { it.uppercase() }}")
            }
        }
        return obj
    }

    private fun checkDelimiterBalance(code: String): String? {
        val stack = ArrayDeque<Char>()
        var inSingle = false
        var inDouble = false
        var inBacktick = false
        var escaped = false
        var i = 0
        while (i < code.length) {
            val c = code[i]
            val next = code.getOrNull(i + 1)
            if (escaped) {
                escaped = false
                i++
                continue
            }
            if (!inSingle && !inDouble && !inBacktick && c == '/' && next == '/') {
                while (i < code.length && code[i] != '\n') i++
                continue
            }
            if (!inSingle && !inDouble && !inBacktick && c == '/' && next == '*') {
                i += 2
                while (i < code.length - 1 && !(code[i] == '*' && code[i + 1] == '/')) i++
                i += 2
                continue
            }
            if ((inSingle || inDouble || inBacktick) && c == '\\') {
                escaped = true
                i++
                continue
            }
            if (c == '\'' && !inDouble && !inBacktick) { inSingle = !inSingle; i++; continue }
            if (c == '"' && !inSingle && !inBacktick) { inDouble = !inDouble; i++; continue }
            if (c == '`' && !inSingle && !inDouble) { inBacktick = !inBacktick; i++; continue }
            if (!inSingle && !inDouble && !inBacktick) {
                when (c) {
                    '{', '(', '[' -> stack.addLast(c)
                    '}' -> if (stack.removeLastOrNull() != '{') return "Unmatched closing '}' near index $i"
                    ')' -> if (stack.removeLastOrNull() != '(') return "Unmatched closing ')' near index $i"
                    ']' -> if (stack.removeLastOrNull() != '[') return "Unmatched closing ']' near index $i"
                }
            }
            i++
        }
        return if (stack.isNotEmpty()) "Unclosed '${stack.last()}' delimiter detected" else null
    }

    private fun timedTest(
        id: String,
        suiteName: String,
        name: String,
        category: TestSuiteCategory,
        sourceFile: String,
        block: () -> String
    ): TestCaseResult {
        val start = System.nanoTime()
        return try {
            val detail = block()
            TestCaseResult(
                id = id,
                suiteName = suiteName,
                name = name,
                category = category,
                status = TestStatus.PASS,
                durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L),
                assertionDetail = detail,
                sourceFile = sourceFile
            )
        } catch (e: TestAssertionException) {
            TestCaseResult(
                id = id,
                suiteName = suiteName,
                name = name,
                category = category,
                status = TestStatus.FAIL,
                durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L),
                assertionDetail = e.message ?: "Assertion failed",
                sourceFile = sourceFile,
                failureTrace = e.message ?: "Assertion failed"
            )
        } catch (e: Exception) {
            TestCaseResult(
                id = id,
                suiteName = suiteName,
                name = name,
                category = category,
                status = TestStatus.FAIL,
                durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L),
                assertionDetail = e.message ?: "Unexpected error",
                sourceFile = sourceFile,
                failureTrace = e.stackTraceToString().take(400)
            )
        }
    }

    private class TestAssertionException(message: String) : RuntimeException(message)

    private fun fail(message: String): Nothing = throw TestAssertionException(message)

    fun mergeJsResults(
        baseSummary: TestRunSummary,
        jsResults: List<TestCaseResult>,
        filter: TestSuiteCategory
    ): TestRunSummary {
        if (jsResults.isEmpty()) return baseSummary
        val filteredJs = if (filter == TestSuiteCategory.ALL) jsResults
        else jsResults.filter { it.category == filter }
        if (filteredJs.isEmpty()) return baseSummary
        val merged = baseSummary.results.filterNot { it.isJsRuntime } + filteredJs
        return TestRunSummary(
            results = merged,
            totalDurationMs = baseSummary.totalDurationMs + filteredJs.sumOf { it.durationMs },
            ranAtMs = System.currentTimeMillis()
        )
    }

    fun appendNetworkAssertionToSpec(
        existingContent: String?,
        method: String,
        url: String,
        expectedStatus: Int
    ): String {
        val cleanUrl = if (url.startsWith("/")) url else "/$url"
        val verb = method.uppercase()
        val testBlock = """  it('returns HTTP $expectedStatus for $verb $cleanUrl', () => {
    expectStatus('$verb', '$cleanUrl', $expectedStatus);
  });"""
        val base = existingContent?.takeIf { it.isNotBlank() } ?: defaultSpecTemplate()
        val closingIdx = base.lastIndexOf("});")
        return if (closingIdx >= 0) {
            base.substring(0, closingIdx).trimEnd() + "\n\n" + testBlock + "\n});"
        } else {
            base.trimEnd() + "\n\n" + testBlock + "\n"
        }
    }

    fun defaultSpecTemplate(): String = """// Automated ARTYVERSE Studio Spec
// Supported live assertions:
//   expectStatus('GET', '/api/users', 200)
//   expectStatus('POST', '/api/users', 401)
//   expectFileContains('App.tsx', 'Array.isArray')
//   expect(1 + 1).toBe(2) // executed in headless WebView JS runtime

describe('Workspace Smoke Suite', () => {
  it('serves seeded users list with 200 OK', () => {
    expectStatus('GET', '/api/users', 200);
  });

  it('serves seeded tasks list with 200 OK', () => {
    expectStatus('GET', '/api/tasks', 200);
  });

  it('guards App.tsx list rendering against null data', () => {
    expectFileContains('App.tsx', 'Array.isArray');
  });
});"""
}
