package com.example.engine

import com.example.ai.PatchParser
import com.example.data.StudioFileEntity

data class FileMetric(
    val path: String,
    val category: String,
    val lines: Int,
    val codeLines: Int,
    val complexity: Int,
    val hooksCount: Int,
    val issues: List<MetricIssue>
)

data class MetricIssue(
    val severity: String, // "HIGH" | "MED" | "LOW"
    val filePath: String,
    val title: String,
    val detail: String
)

data class StudioHealthReport(
    val score: Int, // 0..100
    val totalFiles: Int,
    val totalLines: Int,
    val totalCodeLines: Int,
    val totalComponents: Int,
    val totalRoutes: Int,
    val totalHooks: Int,
    val avgComplexity: Int,
    val fileMetrics: List<FileMetric>,
    val issues: List<MetricIssue>
)

object CodeMetricsEngine {

    private val BRANCH_TOKEN_REGEX = Regex("""\b(?:if|else|for|while|case|catch)\b|\?\s*[^:?]+:|\&\&|\|\|""")
    private val HOOK_REGEX = Regex("""\buse(?:State|Effect|Memo|Callback|Ref|Context|Reducer)\b""")
    private val COMPONENT_REGEX = Regex("""export\s+(?:default\s+)?function\s+[A-Z]\w*|const\s+[A-Z]\w*\s*=""")
    private val ANY_REGEX = Regex(""":\s*any\b|\bas\s+any\b""")

    fun analyzeWorkspace(files: List<StudioFileEntity>): StudioHealthReport {
        val allIssues = mutableListOf<MetricIssue>()
        val metrics = mutableListOf<FileMetric>()
        var totalLines = 0
        var totalCodeLines = 0
        var totalComponents = 0
        var totalHooks = 0

        for (file in files) {
            val lines = file.content.lines()
            totalLines += lines.size
            val codeLines = lines.count { line ->
                val t = line.trim()
                t.isNotEmpty() && !t.startsWith("//") && !t.startsWith("/*") && !t.startsWith("*")
            }
            totalCodeLines += codeLines

            val branches = BRANCH_TOKEN_REGEX.findAll(file.content).count()
            val complexity = (1 + branches).coerceAtMost(99)
            val hooks = HOOK_REGEX.findAll(file.content).count()
            totalHooks += hooks
            if (file.path.endsWith(".tsx", true) || file.path.endsWith(".jsx", true)) {
                totalComponents += COMPONENT_REGEX.findAll(file.content).count().coerceAtLeast(1)
            }

            val fileIssues = mutableListOf<MetricIssue>()

            val anyCount = ANY_REGEX.findAll(file.content).count()
            if (anyCount > 0) {
                fileIssues.add(
                    MetricIssue(
                        severity = "MED",
                        filePath = file.path,
                        title = "Explicit `any` usage ($anyCount)",
                        detail = "Replace explicit `any` with strict interfaces from types.ts."
                    )
                )
            }

            if (file.content.contains(".map(") &&
                (file.path.endsWith(".tsx", true) || file.path.endsWith(".jsx", true)) &&
                !file.content.contains("Array.isArray(")
            ) {
                fileIssues.add(
                    MetricIssue(
                        severity = "HIGH",
                        filePath = file.path,
                        title = "Unchecked .map() render",
                        detail = "Guard array data with Array.isArray() before mapping JSX."
                    )
                )
            }

            if (file.content.contains("fetch(") &&
                (!file.content.contains("try {") || !file.content.contains("catch"))
            ) {
                fileIssues.add(
                    MetricIssue(
                        severity = "HIGH",
                        filePath = file.path,
                        title = "Unprotected fetch() call",
                        detail = "Wrap fetch() and JSON parsing in try/catch with error state."
                    )
                )
            }

            val (_, stripped) = PatchParser.scrubSecrets(file.content)
            if (stripped > 0) {
                fileIssues.add(
                    MetricIssue(
                        severity = "HIGH",
                        filePath = file.path,
                        title = "Possible secret literal ($stripped)",
                        detail = "Remove hardcoded keys/tokens from source files immediately."
                    )
                )
            }

            if (complexity >= 18) {
                fileIssues.add(
                    MetricIssue(
                        severity = "LOW",
                        filePath = file.path,
                        title = "High complexity ($complexity)",
                        detail = "Consider splitting logic into focused helper modules."
                    )
                )
            }

            allIssues.addAll(fileIssues)
            metrics.add(
                FileMetric(
                    path = file.path,
                    category = file.category,
                    lines = lines.size,
                    codeLines = codeLines,
                    complexity = complexity,
                    hooksCount = hooks,
                    issues = fileIssues
                )
            )
        }

        val routes = NestJsEngine.parseRoutes(files).size
        val penalty = allIssues.sumOf {
            when (it.severity) {
                "HIGH" -> 14
                "MED" -> 6
                else -> 3
            }
        }
        val score = (100 - penalty).coerceIn(10, 100)
        val avgComplexity = if (metrics.isEmpty()) 0 else metrics.sumOf { it.complexity } / metrics.size

        return StudioHealthReport(
            score = score,
            totalFiles = files.size,
            totalLines = totalLines,
            totalCodeLines = totalCodeLines,
            totalComponents = totalComponents,
            totalRoutes = routes,
            totalHooks = totalHooks,
            avgComplexity = avgComplexity,
            fileMetrics = metrics.sortedByDescending { it.complexity },
            issues = allIssues.sortedBy {
                when (it.severity) {
                    "HIGH" -> 0
                    "MED" -> 1
                    else -> 2
                }
            }
        )
    }

    data class GlobalSearchHit(
        val filePath: String,
        val category: String,
        val lineNumber: Int,
        val snippet: String
    )

    fun searchAcrossFiles(files: List<StudioFileEntity>, rawQuery: String, limit: Int = 60): List<GlobalSearchHit> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val hits = mutableListOf<GlobalSearchHit>()
        for (file in files) {
            val lines = file.content.lines()
            for (idx in lines.indices) {
                val line = lines[idx]
                if (line.contains(q, ignoreCase = true)) {
                    hits.add(
                        GlobalSearchHit(
                            filePath = file.path,
                            category = file.category,
                            lineNumber = idx + 1,
                            snippet = line.trim().take(120)
                        )
                    )
                    if (hits.size >= limit) return hits
                }
            }
        }
        return hits
    }
}

data class StudioSnippet(
    val id: String,
    val title: String,
    val tag: String,
    val description: String,
    val targetExtension: String,
    val code: String
)

object StudioSnippetLibrary {
    val snippets: List<StudioSnippet> = listOf(
        StudioSnippet(
            id = "aurora_kpi_card",
            title = "Aurora Glass KPI Card",
            tag = "TSX",
            description = "Luminous stat card with frosted backdrop and neon indicator",
            targetExtension = ".tsx",
            code = """export function AuroraKpiCard({ label, value, delta }: { label: string; value: string; delta: string }) {
  return (
    <div className="border border-cyan-400/30 bg-[#0d1220]/80 backdrop-blur-md p-4">
      <p className="text-[10px] tracking-[0.2em] text-cyan-300 uppercase">{label}</p>
      <div className="mt-1 flex items-baseline justify-between">
        <span className="text-2xl font-bold text-white">{value}</span>
        <span className="text-xs text-lime-300">{delta}</span>
      </div>
    </div>
  );
}"""
        ),
        StudioSnippet(
            id = "safe_fetch_hook",
            title = "Safe API Fetch Hook",
            tag = "TS",
            description = "Typed React hook with try/catch, error state, and Array.isArray guard",
            targetExtension = ".ts",
            code = """import { useEffect, useState } from 'react';

export function useSafeCollection<T>(endpoint: string) {
  const [items, setItems] = useState<T[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const res = await fetch(endpoint);
        if (!res.ok) throw new Error('HTTP ' + res.status);
        const data = await res.json();
        if (active) setItems(Array.isArray(data) ? data : []);
      } catch (e) {
        if (active) setError(e instanceof Error ? e.message : 'Request failed');
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => { active = false; };
  }, [endpoint]);

  return { items, loading, error };
}"""
        ),
        StudioSnippet(
            id = "nestjs_guarded_ctrl",
            title = "NestJS Guarded Controller",
            tag = "NEST",
            description = "Full CRUD controller protected by JwtAuthGuard",
            targetExtension = ".controller.ts",
            code = """import { Controller, Get, Post, Patch, Delete, Body, Param, UseGuards } from '@nestjs/common';

@Controller('api/items')
export class ItemsController {
  @Get() findAll() { return { resource: 'items' }; }
  @Get(':id') findOne(@Param('id') id: string) { return { id }; }
  @Post() @UseGuards('JwtAuthGuard') create(@Body() dto: Record<string, unknown>) { return { created: true, dto }; }
  @Patch(':id') @UseGuards('JwtAuthGuard') update(@Param('id') id: string, @Body() dto: Record<string, unknown>) { return { id, dto }; }
  @Delete(':id') @UseGuards('JwtAuthGuard') remove(@Param('id') id: string) { return { id, deleted: true }; }
}"""
        ),
        StudioSnippet(
            id = "dto_schema",
            title = "Validated DTO Schema",
            tag = "DTO",
            description = "class-validator DTO template with required & optional fields",
            targetExtension = ".dto.ts",
            code = """import { IsString, IsEmail, IsOptional } from 'class-validator';

export class CreateMemberDto {
  @IsString() name: string;
  @IsEmail() email: string;
  @IsString() @IsOptional() role?: 'architect' | 'developer' | 'designer';
}"""
        ),
        StudioSnippet(
            id = "smoke_spec",
            title = "JS Runtime Smoke Spec",
            tag = "SPEC",
            description = "Automated API & component assertion suite for Headless JS Runner",
            targetExtension = ".spec.ts",
            code = """describe('API & Render Smoke', () => {
  it('returns 200 for GET /api/users', () => {
    expectStatus('GET', '/api/users', 200);
  });

  it('blocks unauthenticated POST /api/users', () => {
    expectStatus('POST', '/api/users', 401);
  });

  it('guards list rendering with Array.isArray', () => {
    expectFileContains('App.tsx', 'Array.isArray');
  });
});"""
        )
    )
}
