# Skills & Tools Lock (`SKILLS_LOCK.md`)

Recorded per `docsPRD/Agentic-Development-Prompts/03_SKILLS_AND_TOOLS.md` for Sprint 3 Desktop (2026-12-12).

| Name | Source / Path | Scope / Stage | Status | Notes |
|---|---|---|---|---|
| `brainstorming` | `C:\Users\HP OMEN\.gemini\config\skills\brainstorming\SKILL.md` | Architecture & design alignment | Used | Applied to select KMP Compose Desktop reusing `:core-prayer` & `:core-astronomy` |
| `writing-plans` | `C:\Users\HP OMEN\.gemini\config\skills\writing-plans\SKILL.md` | Implementation planning | Used | Structured task ledger & dependency order |
| `test-driven-development` | `C:\Users\HP OMEN\.gemini\config\skills\test-driven-development\SKILL.md` | Domain, scheduler & adapter implementation | Used | RED-GREEN-REFACTOR for scheduler, city DB, adapters |
| `verification-before-completion` | `C:\Users\HP OMEN\.gemini\config\skills\verification-before-completion\SKILL.md` | Quality gate | Used | Fresh command & live verification evidence required |
| `figcraft-mcp-design` | `C:\Users\HP OMEN\.agents\skills\figcraft-mcp-design\SKILL.md` + `D:\ArtCraft\FigCraft\figcraft-cli.exe` | UI/UX tokens, canvas frames, visual exports | Used | Executed via `figcraft-cli.exe` (`run`, `export`, `render`); `.mcp.json` added for IDE MCP |
| `avoid-ai-writing` (Humanizer) | `C:\Users\HP OMEN\.gemini\config\skills\avoid-ai-writing\SKILL.md` | UI copywriting & docs | Used | Audited UI strings, notifications, menus, and docs to remove AI-isms |
| `platform-design` | `C:\Users\HP OMEN\.agents\skills\platform-design\SKILL.md` | Desktop HIG / Material 3 / WCAG 2.2 AA | Used | Applied keyboard focus, contrast, sizing, desktop navigation |
| `ktlint` / `detekt` / `wix` / `makensis` | Local CLI check | Lint & installer binaries | Unavailable (Substituted) | Missing globally; substituted Gradle Kotlin warnings-as-errors / Android `lintDebug` / `jpackage` (`createDistributable`) |
