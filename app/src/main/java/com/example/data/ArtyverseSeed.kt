package com.example.data

object ArtyverseSeed {
    const val SCHEMA_VERSION = STUDIO_SCHEMA_VERSION
    const val DEFAULT_MODEL = "gemini-4-hydrogen"

    val defaultProject = ProjectEntity(
        id = DEFAULT_PROJECT_ID,
        name = "ARTYVERSE WORKSPACE",
        schemaVersion = SCHEMA_VERSION,
        activeModel = DEFAULT_MODEL
    )

    val initialMockDb: Map<String, String> = linkedMapOf(
        "api/users" to """[
  { "id": "u_01", "name": "System Architect", "email": "architect@artyverse.studio", "role": "architect", "status": "active" },
  { "id": "u_02", "name": "Mobile Engineer", "email": "mobile@artyverse.studio", "role": "developer", "status": "active" },
  { "id": "u_03", "name": "UI Designer", "email": "design@artyverse.studio", "role": "designer", "status": "idle" }
]""",
        "api/tasks" to """[
  { "id": "t_01", "title": "Ship core mobile flow", "priority": "P0", "done": false },
  { "id": "t_02", "title": "Validate NestJS DTO schema", "priority": "P1", "done": false },
  { "id": "t_03", "title": "Sync project to GitHub branch", "priority": "P2", "done": true }
]"""
    )

    val initialFiles: List<StudioFileEntity> = listOf(
        StudioFileEntity(
            id = "file_index_html",
            path = "index.html",
            language = "html",
            category = "frontend",
            content = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>ARTYVERSE Omni Sandbox</title>
</head>
<body class="bg-[#070709] text-[#F5F5F5] min-h-screen">
  <div id="root"></div>
</body>
</html>"""
        ),
        StudioFileEntity(
            id = "file_styles_css",
            path = "styles.css",
            language = "css",
            category = "frontend",
            content = """:root { --bg: #070709; --lime: #CCFF00; --grid: #22242C; }
* { box-sizing: border-box; border-radius: 0px; }
body { margin: 0; font-family: 'Inter', system-ui, sans-serif; background: var(--bg); }"""
        ),
        StudioFileEntity(
            id = "file_types_ts",
            path = "types.ts",
            language = "typescript",
            category = "shared",
            content = """export interface UserRecord {
  id: string;
  name: string;
  email: string;
  role: 'architect' | 'developer' | 'designer';
  status: 'active' | 'idle';
}
export interface TaskRecord {
  id: string;
  title: string;
  priority: 'P0' | 'P1' | 'P2';
  done: boolean;
}"""
        ),
        StudioFileEntity(
            id = "file_app_tsx",
            path = "App.tsx",
            language = "tsx",
            category = "frontend",
            content = """import React, { useEffect, useState } from 'react';
import type { UserRecord, TaskRecord } from './types';

export default function App() {
  const [users, setUsers] = useState<UserRecord[]>([]);
  const [tasks, setTasks] = useState<TaskRecord[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    (async () => {
      try {
        const [uRes, tRes] = await Promise.all([fetch('/api/users'), fetch('/api/tasks')]);
        const uData = await uRes.json();
        const tData = await tRes.json();
        setUsers(Array.isArray(uData) ? uData : []);
        setTasks(Array.isArray(tData) ? tData : []);
      } catch (e) {
        setError(e instanceof Error ? e.message : 'Failed to load mock API');
      }
    })();
  }, []);

  return (
    <div className="min-h-screen bg-[#070709] text-[#F5F5F5] p-6 font-mono">
      <header className="border border-[#22242C] p-4 mb-4 flex items-center justify-between">
        <div>
          <p className="text-[10px] tracking-[0.2em] text-[#CCFF00]">OMNI-ENGINE v3.0 // FINAL LOCKED</p>
          <h1 className="text-xl font-bold tracking-tight">ARTYVERSE WORKSPACE</h1>
        </div>
        <span className="border border-[#CCFF00] px-2 py-1 text-xs text-[#CCFF00]">REACT + TS + ESM</span>
      </header>
      {error && <div className="border border-[#FF3B30] text-[#FF3B30] p-3 mb-4 text-xs">{error}</div>}
      <div className="grid md:grid-cols-2 gap-4">
        <section className="border border-[#22242C] bg-[#101116] p-4">
          <h2 className="text-xs text-[#8A8F98] mb-3">GET /api/users ({users.length})</h2>
          {users.map((u) => (
            <div key={u.id} className="border-t border-[#22242C] py-2 flex justify-between text-xs">
              <span>{u.name}</span>
              <span className="text-[#CCFF00]">{u.role}</span>
            </div>
          ))}
        </section>
        <section className="border border-[#22242C] bg-[#101116] p-4">
          <h2 className="text-xs text-[#8A8F98] mb-3">GET /api/tasks ({tasks.length})</h2>
          {tasks.map((t) => (
            <div key={t.id} className="border-t border-[#22242C] py-2 flex justify-between text-xs">
              <span className={t.done ? 'line-through text-[#8A8F98]' : ''}>{t.title}</span>
              <span className="text-[#38BDF8]">{t.priority}</span>
            </div>
          ))}
        </section>
      </div>
    </div>
  );
}"""
        ),
        StudioFileEntity(
            id = "file_users_dto",
            path = "users.dto.ts",
            language = "typescript",
            category = "backend",
            content = """import { IsString, IsEmail, IsOptional } from 'class-validator';
export class CreateUserDto {
  @IsString() name: string;
  @IsEmail() email: string;
  @IsString() @IsOptional() role?: 'architect' | 'developer' | 'designer';
}
export class UpdateUserDto {
  @IsString() @IsOptional() name?: string;
  @IsString() @IsOptional() status?: 'active' | 'idle';
}"""
        ),
        StudioFileEntity(
            id = "file_users_ctrl",
            path = "users.controller.ts",
            language = "typescript",
            category = "backend",
            content = """import { Controller, Get, Post, Patch, Delete, Body, Param, UseGuards } from '@nestjs/common';
import { CreateUserDto, UpdateUserDto } from './users.dto';
@Controller('api/users')
export class UsersController {
  @Get() findAll() { return { resource: 'users' }; }
  @Get(':id') findOne(@Param('id') id: string) { return { id }; }
  @Post() @UseGuards('JwtAuthGuard') create(@Body() dto: CreateUserDto) { return { created: true, dto }; }
  @Patch(':id') @UseGuards('JwtAuthGuard') update(@Param('id') id: string, @Body() dto: UpdateUserDto) { return { id, updated: true, dto }; }
  @Delete(':id') @UseGuards('JwtAuthGuard') remove(@Param('id') id: string) { return { id, deleted: true }; }
}"""
        )
    )

    val initialMessages: List<ChatMessageEntity> = listOf(
        ChatMessageEntity(
            id = "msg_welcome",
            role = "assistant",
            modelTag = "SYSTEM // v3.0",
            content = "ARTYVERSE // STUDIO IDE v3.0 initialized.\n\n• 6 workspace files seeded (`index.html`, `styles.css`, `types.ts`, `App.tsx`, `users.dto.ts`, `users.controller.ts`).\n• Live Sandbox with React/TSX, Tailwind, `esm.sh` import maps & `/api/*` interception active.\n• Automated Test Suite (`TESTS`), NestJS Inspector (`INSPECT`), WebSocket CRDT Collaboration, and Hardened GitHub Sync (`GIT`) ready.\n\nAsk me to refactor components, add NestJS controllers, write specs, or tap a prompt chip below."
        )
    )

    val promptChips: List<PromptChip> = listOf(
        PromptChip(
            "swiss_ui",
            "⚡ Swiss UI Component",
            "Enhance App.tsx with a sharper Swiss Cyber-Editorial KPI telemetry strip and interactive task toggle buttons with strict 0px borders."
        ),
        PromptChip(
            "react_dash",
            "⚛️ React + TS Dashboard",
            "Upgrade App.tsx into a full interactive dashboard that supports creating new users and tasks via POST /api/users and POST /api/tasks with Bearer JWT header, error banners, and Array.isArray guards."
        ),
        PromptChip(
            "esm_pkg",
            "📦 Add ESM Package",
            "Update App.tsx to import icons or utilities from an esm.sh package (e.g. lucide-react) while keeping strict TypeScript types."
        ),
        PromptChip(
            "nestjs_crud",
            "🔌 NestJS CRUD + Guard",
            "Add tasks.dto.ts and tasks.controller.ts with @Controller('api/tasks'), @UseGuards('JwtAuthGuard'), class-validator DTO decorators, and full CRUD endpoints."
        ),
        PromptChip(
            "mobile_pwa",
            "📱 Mobile-First PWA",
            "Refactor App.tsx and styles.css for crisp mobile-first 390px layout with >= 44px touch targets and safe padding."
        ),
        PromptChip(
            "strict_ts",
            "🛡️ Strict TS Audit",
            "Audit all TypeScript/TSX files for strict type safety, eliminate any implicit any, add Array.isArray guards, and wrap fetch/JSON.parse in try-catch."
        ),
        PromptChip(
            "debug_harden",
            "🐛 Debug & Harden",
            "Harden error boundaries, empty states, and API error handling across App.tsx and users.controller.ts. Output patched files with ```tsx file=... blocks."
        )
    )
}
