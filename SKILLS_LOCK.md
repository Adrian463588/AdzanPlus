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
| `platform-design` | `C:\Users\HP OMEN\.agents\skills\platform-design\SKILL.md` | Desktop HIG / Material 3 / WCAG 2.2 AA | Used | Applied keyboard focus, contrast, sizing, desktop navigation, macOS Apple HIG menu/traffic-light/Spaces conventions |
| `apple-design` + `write-swift` | `C:\Users\HP OMEN\.agents\skills\apple-design\SKILL.md` + `write-swift\SKILL.md` | iOS & iPadOS UI/UX, WidgetKit & Swift 5/6 conventions | Used | Applied iOS 16+ SwiftUI `ObservableObject`, `NavigationSplitView`, WidgetKit live timers, Dynamic Type, haptics, and `.caf` notification audio constraints |
| `ktlint` / `detekt` / `wix` / `makensis` / `xcodebuild` / `swiftlint` (on Windows) | Local CLI check | Lint, installer & Apple SDK binaries | Unavailable (Substituted) | Missing on Windows host; substituted Gradle Kotlin verification, Android `lintDebug`, Windows `swift test 6.4.2` (`AdzanNotifDomain`), static `pbxproj`/CAF checks, and macOS `scripts/verify-ios.sh` / `scripts/verify-macos.sh` gates |
