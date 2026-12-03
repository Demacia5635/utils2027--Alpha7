# Claude Code and Codex setup on Windows (2027 repo)

Install the shared tools once per computer. Open this repository folder in VS Code and follow the check for your chosen extension.

## 1. frc-mcp (WPILib 2027 docs)

Skip if `frc-mcp --version` already works in PowerShell.

```powershell
# Scoop, if you don't have it
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
irm get.scoop.sh | iex

scoop bucket add fikretyukselit https://github.com/fikretyukselit/scoop-bucket
scoop install frc-mcp
frc-mcp sync
frc-mcp verify "C:\full\path\to\utils2027--Alpha7"   # should say season=2027
```

## 2. codebase-memory-mcp (code graph)

```powershell
Invoke-WebRequest -Uri https://raw.githubusercontent.com/DeusData/codebase-memory-mcp/main/install.ps1 -OutFile install.ps1
Unblock-File .\install.ps1
.\install.ps1 --skip-config
```

`--skip-config` installs only the program (to `%LOCALAPPDATA%\Programs\codebase-memory-mcp`, added to your PATH). The repo's `.mcp.json` already connects it, so the installer doesn't need to change any Claude settings. If PowerShell blocks the script, run `Set-ExecutionPolicy -Scope Process Bypass` first. SmartScreen may warn because the program is unsigned: "More info" → "Run anyway".

Open a **new** PowerShell and check: `codebase-memory-mcp --version`.

Nothing is sent anywhere: indexing and queries run on your computer.

## 3. Mermaid (diagrams in docs)

In VS Code: Extensions → install **Markdown Preview Mermaid Support** (`bierner.markdown-mermaid`). VS Code also suggests it when you open the repo. Then open `docs/ai/ARCHITECTURE.md` and press `Ctrl+Shift+V`.

## 4. Check in Claude Code

1. Restart VS Code (so it sees the new PATH).
2. In the Claude Code panel type `/mcp`. You should see `frc` and `codebase-memory`, both connected.
3. The first time, ask Claude: "index this repo with codebase-memory". After that it stays up to date while Claude is open.

## 5. Check in Codex for VS Code

1. Install OpenAI's Codex extension (`openai.chatgpt`), sign in with your own account and open a local session at the repository root. Trust this repository after reviewing its configuration. Start a fresh session after changing the configuration.
2. Check that `frc` and `codebase-memory` are available in the MCP settings. Ask Codex to verify the repository season with frc and query the code graph. Both executables from steps 1–2 must be on the PATH inherited by VS Code.
3. Type `$` in the prompt to select a team skill. Try `$teacher off`, then `$teacher on`. Ask for the pinned WPILib version and its source: the answer should be 2027.0.0-alpha-7. Try `$safety` on a changed file and check for a file-scoped safety report.
4. Ask Codex to compile with the installed WPILib 2027 Java 25 JDK. In PowerShell use `.\gradlew.bat compileJava "-Dorg.gradle.java.home=C:/Users/Public/wpilib/<2027 folder>/jdk"` after replacing the placeholder. Record the actual result.
5. Keep deploy manual. The Codex prefix rule covers direct wrapper deploy commands; it is not a general Gradle task filter. The shared project instructions prohibit deployment in all forms. To test the rule with the optional Codex CLI, use the policy checker below, which only evaluates command tokens.

```powershell
codex execpolicy check --rules .codex/rules/robot.rules -- '.\gradlew.bat' deploy
```

## Troubleshooting

- `codebase-memory` shows failed → the program isn't on PATH. Close all VS Code windows and open again, or put the full path to `codebase-memory-mcp.exe` in `.mcp.json` on your computer only (don't commit it).
- `frc` shows failed → run `frc-mcp sync` again. frc-mcp doesn't work through a proxy.
- Updating codebase-memory later: run the same `install.ps1` again.
