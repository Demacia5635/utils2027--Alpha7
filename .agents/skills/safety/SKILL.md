---
name: safety
description: Run the safety-reviewer agent on the current changes (or on given files) and report what could damage the robot or hurt someone. Runs only when the user types $safety.
---

Read and follow the team's full workflow in `.claude/skills/safety/SKILL.md` from the repository root. Use the user's text after `$safety` (or their natural-language request) wherever the workflow refers to `$ARGUMENTS`. When no scope or argument is given, apply the workflow's empty-input behavior. For a delegated review, use the Codex agent named `safety-reviewer`. If delegation is unavailable, apply its source checklist yourself and say so.
