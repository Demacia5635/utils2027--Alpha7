---
name: cr
description: Code review of a student's robot code (a mechanism branch, PR, folder or the current changes) against Demacia's review checklist, written like a team mentor's CR. Use when the user types $cr or asks for a code review, CR, or feedback on their code.
---

Read and follow the team's full workflow in `.claude/skills/cr/SKILL.md` from the repository root. Use the user's text after `$cr` (or their natural-language request) wherever the workflow refers to `$ARGUMENTS`. When no scope or argument is given, apply the workflow's empty-input behavior. For a delegated review, use the Codex agent named `safety-reviewer`. If delegation is unavailable, apply its source checklist yourself and say so.
