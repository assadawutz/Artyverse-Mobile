package com.example

import com.example.ai.PatchParser
import com.example.data.ArtyverseSeed
import com.example.data.ExportManager
import com.example.data.StudioFileEntity
import com.example.engine.NestJsEngine
import com.example.engine.SandboxBuilder
import com.example.engine.TestRunnerEngine
import com.example.engine.TestStatus
import com.example.engine.TestSuiteCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudioCoreEngineTest {

    @Test
    fun `seed workspace parses NestJS routes and enforces JWT guard and DTO validation`() {
        val routes = NestJsEngine.parseRoutes(ArtyverseSeed.initialFiles)
        assertTrue("Expected at least 5 parsed routes", routes.size >= 5)

        val unauthPost = NestJsEngine.execute(
            method = "POST",
            rawUrl = "/api/users",
            bodyText = """{"name":"Test","email":"t@artyverse.studio"}""",
            bearerToken = null,
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertEquals(401, unauthPost.status)
        assertTrue(unauthPost.guardTriggered)

        val invalidDto = NestJsEngine.execute(
            method = "POST",
            rawUrl = "/api/users",
            bodyText = """{"email":"not-valid"}""",
            bearerToken = "Bearer dev-token",
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertEquals(400, invalidDto.status)
        assertTrue(invalidDto.validationErrors.isNotEmpty())

        val validPost = NestJsEngine.execute(
            method = "POST",
            rawUrl = "/api/users",
            bodyText = """{"name":"QA Lead","email":"qa@artyverse.studio","role":"developer"}""",
            bearerToken = "Bearer dev-token",
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertEquals(201, validPost.status)
    }

    @Test
    fun `automated test runner passes all built-in React, NestJS, and custom spec suites`() {
        val specFile = StudioFileEntity(
            id = "spec_smoke",
            path = "app.spec.ts",
            language = "typescript",
            category = "test",
            content = TestRunnerEngine.defaultSpecTemplate()
        )
        val summary = TestRunnerEngine.runAllSuites(
            files = ArtyverseSeed.initialFiles + specFile,
            mockDb = ArtyverseSeed.initialMockDb,
            filter = TestSuiteCategory.ALL
        )
        assertTrue("Expected test cases to execute", summary.totalCount >= 12)
        assertEquals(
            "Unexpected failures: ${summary.results.filter { it.status == TestStatus.FAIL }.joinToString { "${it.name}: ${it.assertionDetail}" }}",
            0,
            summary.failedCount
        )
    }

    @Test
    fun `patch parser extracts code fences and scrubs leaked secrets`() {
        val fakeToken = "ghp_" + "A".repeat(28)
        val md = """
            Updated component:
            ```tsx file=App.tsx
            export default function App() { const tok = "$fakeToken"; return <div>{tok}</div>; }
            ```
        """.trimIndent()

        val patches = PatchParser.extractPatches(md, ArtyverseSeed.initialFiles)
        assertEquals(1, patches.size)
        assertEquals("App.tsx", patches[0].filePath)
        assertTrue(patches[0].secretStrippedCount >= 1)
        assertFalse(patches[0].newContent.contains(fakeToken))
        assertTrue(patches[0].newContent.contains("[REDACTED_SECRET]"))
    }

    @Test
    fun `sandbox builder generates valid HTML with importmap and escapes closing script tags`() {
        val files = ArtyverseSeed.initialFiles + ArtyverseSeed.initialFiles.first { it.path == "App.tsx" }
            .copy(id = "extra", path = "Extra.tsx", content = "import { Sparkles } from 'lucide-react'; export const s = '</script>';")
        val html = SandboxBuilder.buildHtmlDocument(files, ArtyverseSeed.initialMockDb, offlineCacheEnabled = true)
        assertTrue(html.contains("<script type=\"importmap\">"))
        assertTrue(html.contains("https://esm.sh/lucide-react"))
        assertTrue(html.contains("<\\/script"))
    }

    @Test
    fun `workspace JSON backup strips secrets and round-trips cleanly`() {
        val envFile = StudioFileEntity(
            id = "file_env",
            path = ".env.local",
            language = "plaintext",
            category = "frontend",
            content = "SECRET_KEY=super_secret_123"
        )
        val json = ExportManager.buildWorkspaceJson(
            project = ArtyverseSeed.defaultProject,
            files = ArtyverseSeed.initialFiles + envFile,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertFalse("Exported backup must never contain .env files", json.contains(".env.local"))
        assertFalse("Exported backup must never contain secret values", json.contains("super_secret_123"))

        val (restoredFiles, restoredDb) = ExportManager.parseWorkspaceBackup(json)
        assertEquals(ArtyverseSeed.initialFiles.size, restoredFiles.size)
        assertTrue(restoredDb.containsKey("api/users"))
        assertTrue(restoredDb.containsKey("api/tasks"))
    }

    @Test
    fun `secret crypto encrypts and decrypts cleanly with non-plaintext stored payload`() {
        val secret = "sk-test-" + "z9".repeat(12)
        val encrypted = com.example.data.SecretCrypto.encrypt(secret)
        assertTrue("Encrypted payload must be tagged", com.example.data.SecretCrypto.isEncryptedPayload(encrypted))
        assertFalse("Encrypted payload must not expose raw secret", encrypted.contains(secret))
        assertEquals(secret, com.example.data.SecretCrypto.decrypt(encrypted))
    }

    @Test
    fun `mock db composite key isolates collections across projects`() {
        val k1 = com.example.data.MockDbEntity.keyFor("proj_a", "api/users")
        val k2 = com.example.data.MockDbEntity.keyFor("proj_b", "api/users")
        assertFalse("Different projects must have distinct mockDb primary keys", k1 == k2)
        assertTrue(k1.contains("proj_a") && k1.contains("api/users"))
    }

    @Test
    fun `network recorder bridge and spec assertion generator wire cleanly`() {
        val html = SandboxBuilder.buildHtmlDocument(
            ArtyverseSeed.initialFiles,
            ArtyverseSeed.initialMockDb,
            offlineCacheEnabled = true
        )
        assertTrue("Sandbox must emit network bridge events", html.contains("sendBridge('network'"))

        val updatedSpec = TestRunnerEngine.appendNetworkAssertionToSpec(
            existingContent = TestRunnerEngine.defaultSpecTemplate(),
            method = "GET",
            url = "/api/users",
            expectedStatus = 200
        )
        assertTrue(updatedSpec.contains("expectStatus('GET', '/api/users', 200)"))
        assertTrue(updatedSpec.contains("returns HTTP 200 for GET /api/users"))

        val specFile = StudioFileEntity(
            id = "spec_net",
            path = "app.spec.ts",
            language = "typescript",
            category = "test",
            content = updatedSpec
        )
        val summary = TestRunnerEngine.runAllSuites(
            files = ArtyverseSeed.initialFiles + specFile,
            mockDb = ArtyverseSeed.initialMockDb,
            filter = TestSuiteCategory.CUSTOM
        )
        assertEquals(0, summary.failedCount)
        assertTrue(summary.passedCount >= 4)
    }

    @Test
    fun `headless js test runner builds escaped harness and merges parsed results`() {
        val harness = com.example.engine.HeadlessJsTestRunner.buildHarnessHtml(
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertTrue(harness.contains("ArtyTestBridge"))
        assertTrue(harness.contains("ReactDOM.createRoot"))

        val sampleJson = """[{"id":"js_react_mount","suiteName":"JS Runtime","name":"mounts App.tsx","category":"REACT","status":"PASS","durationMs":42,"assertionDetail":"Rendered 640 DOM chars","sourceFile":"App.tsx","failureTrace":""}]"""
        val parsed = com.example.engine.HeadlessJsTestRunner.parseResultsJson(sampleJson)
        assertEquals(1, parsed.size)
        assertTrue(parsed[0].isJsRuntime)
        assertEquals(TestStatus.PASS, parsed[0].status)

        val base = TestRunnerEngine.runAllSuites(
            ArtyverseSeed.initialFiles,
            ArtyverseSeed.initialMockDb,
            TestSuiteCategory.ALL
        )
        val merged = TestRunnerEngine.mergeJsResults(base, parsed, TestSuiteCategory.ALL)
        assertEquals(base.totalCount + 1, merged.totalCount)
    }

    @Test
    fun `code metrics engine scores seed cleanly detects risks and supports global search`() {
        val cleanReport = com.example.engine.CodeMetricsEngine.analyzeWorkspace(ArtyverseSeed.initialFiles)
        assertTrue("Expected positive health score", cleanReport.score in 50..100)
        assertEquals(ArtyverseSeed.initialFiles.size, cleanReport.totalFiles)
        assertTrue("Expected parsed NestJS routes in metrics", cleanReport.totalRoutes >= 5)

        val riskyFile = StudioFileEntity(
            id = "risky_1",
            path = "RiskyWidget.tsx",
            language = "typescript",
            category = "frontend",
            content = """
                export function RiskyWidget(props: any) {
                  const data = props.items;
                  return <div>{data.map((x: any) => <span>{x}</span>)}</div>;
                }
            """.trimIndent()
        )
        val riskyReport = com.example.engine.CodeMetricsEngine.analyzeWorkspace(listOf(riskyFile))
        assertTrue("Expected explicit any issue", riskyReport.issues.any { it.title.contains("any") })
        assertTrue("Expected unchecked map issue", riskyReport.issues.any { it.title.contains(".map()") })

        val hits = com.example.engine.CodeMetricsEngine.searchAcrossFiles(ArtyverseSeed.initialFiles, "Controller")
        assertTrue("Expected cross-file search hits for Controller", hits.isNotEmpty())

        assertTrue("Expected snippet library templates", com.example.engine.StudioSnippetLibrary.snippets.size >= 5)
    }

    @Test
    fun `sandbox and headless runner inject dynamic guarded routes and balanced interface stripping`() {
        val itemsCtrl = StudioFileEntity(
            id = "ctrl_items",
            path = "items.controller.ts",
            language = "typescript",
            category = "backend",
            content = """
                import { Controller, Get, Post, UseGuards } from '@nestjs/common';

                @UseGuards('JwtAuthGuard')
                @Controller('api/items')
                export class ItemsController {
                  @Get() findAll() { return []; }
                  @Post() create() { return {}; }
                }
            """.trimIndent()
        )
        val files = ArtyverseSeed.initialFiles + itemsCtrl
        val html = SandboxBuilder.buildHtmlDocument(files, ArtyverseSeed.initialMockDb, offlineCacheEnabled = true)
        assertTrue("Sandbox must include dynamic GUARDED_ROUTES for api/items", html.contains("\"basePath\":\"api/items\""))
        assertTrue("Sandbox must include balanced interface stripper", html.contains("stripInterfacesBalanced"))

        val harness = com.example.engine.HeadlessJsTestRunner.buildHarnessHtml(files, ArtyverseSeed.initialMockDb)
        assertTrue("Headless runner must include dynamic GUARDED_ROUTES for api/items", harness.contains("\"basePath\":\"api/items\""))
        assertTrue("Headless runner must include balanced interface stripper", harness.contains("stripInterfacesBalanced"))

        // Class-level @UseGuards must block GET /api/items when unauthenticated
        val unauthGet = NestJsEngine.execute("GET", "/api/items", null, null, files, ArtyverseSeed.initialMockDb)
        assertEquals(401, unauthGet.status)
        assertTrue(unauthGet.guardTriggered)
    }

    @Test
    fun `nestjs PATCH allows partial DTO updates while still validating provided fields`() {
        val patchOk = NestJsEngine.execute(
            method = "PATCH",
            rawUrl = "/api/users/u_01",
            bodyText = """{"status":"idle"}""",
            bearerToken = "Bearer valid-token",
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertEquals(200, patchOk.status)

        val patchBadType = NestJsEngine.execute(
            method = "PATCH",
            rawUrl = "/api/users/u_01",
            bodyText = """{"name":12345}""",
            bearerToken = "Bearer valid-token",
            files = ArtyverseSeed.initialFiles,
            mockDb = ArtyverseSeed.initialMockDb
        )
        assertEquals(400, patchBadType.status)
        assertTrue(patchBadType.validationErrors.any { it.contains("name") })

        // Verify PATCH referencing a full Create*Dto (required name + email) allows partial fields
        val fullDtoPatchCtrl = StudioFileEntity(
            id = "ctrl_contacts",
            path = "contacts.controller.ts",
            language = "typescript",
            category = "backend",
            content = """
                import { Controller, Patch, Body } from '@nestjs/common';
                import { CreateUserDto } from './users.dto';
                @Controller('api/contacts')
                export class ContactsController {
                  @Patch(':id') update(@Body() dto: CreateUserDto) { return dto; }
                }
            """.trimIndent()
        )
        val contactsDb = mapOf("api/contacts" to """[{"id":"c_01","name":"Alice","email":"alice@arty.dev"}]""")
        val partialOk = NestJsEngine.execute(
            method = "PATCH",
            rawUrl = "/api/contacts/c_01",
            bodyText = """{"role":"architect"}""",
            bearerToken = null,
            files = ArtyverseSeed.initialFiles + fullDtoPatchCtrl,
            mockDb = contactsDb
        )
        assertEquals(200, partialOk.status)

        val partialBadEmail = NestJsEngine.execute(
            method = "PATCH",
            rawUrl = "/api/contacts/c_01",
            bodyText = """{"email":"not-an-email"}""",
            bearerToken = null,
            files = ArtyverseSeed.initialFiles + fullDtoPatchCtrl,
            mockDb = contactsDb
        )
        assertEquals(400, partialBadEmail.status)
        assertTrue(partialBadEmail.validationErrors.any { it.contains("email") })
    }

    @Test
    fun `spec test extractor handles object literals and verifies 401 auth expectations`() {
        val spec = StudioFileEntity(
            id = "spec_obj",
            path = "custom.spec.ts",
            language = "typescript",
            category = "test",
            content = """
                describe('Nested Braces Suite', () => {
                  it('blocks unauthenticated POST with object payload', () => {
                    const sample = { name: 'Alice', meta: { role: 'admin' } };
                    expect(sample.meta.role).toBe('admin');
                    expectStatus('POST', '/api/users', 401);
                    expectStatus('GET', '/api/users', 200);
                  });
                });
            """.trimIndent()
        )
        val blocks = TestRunnerEngine.extractSpecTestBlocks(spec.content)
        assertEquals(1, blocks.size)
        assertTrue("Body must not be truncated at inner object literal", blocks[0].second.contains("expectStatus('GET', '/api/users', 200)"))

        val summary = TestRunnerEngine.runAllSuites(
            files = ArtyverseSeed.initialFiles + spec,
            mockDb = ArtyverseSeed.initialMockDb,
            filter = TestSuiteCategory.CUSTOM
        )
        assertEquals(0, summary.failedCount)
        assertEquals(1, summary.passedCount)
    }

    @Test
    fun `github sync client url encodes branches and spaced paths cleanly`() {
        val client = com.example.engine.GitHubSyncClient()
        assertEquals("feat/aurora%20ui", client.encodePathSegments("feat/aurora ui"))
        assertEquals("src/my%20components/Hero%20Card.tsx", client.encodePathSegments("/src/my components/Hero Card.tsx"))
        assertEquals("feat%2Faurora%20ui", client.encodeQueryValue("feat/aurora ui"))
    }
}
