# CLAUDE.md — SDD Time-Off Demo
*This file is the agent's project context. Read it at the start of every session. Update it when decisions are made that aren't in the spec or plan.*

---

## What this project is

A demo workspace for the Aditi Backend Engineers Community Tech Talk #1 — Spec-Driven Development. It contains **one feature** (time-off request & approval) implemented twice from a single shared specification: once in Python/FastAPI, once in Java/Spring Boot.

**The point of this project is to show the SDD workflow in action, not to build production software.** Scope is tightly bounded by the constitution. If you think something is missing, check the out-of-scope list in the spec before adding it.

---

## Repository layout

```
sdd-timeoff-demo/
├── .specify/memory/constitution.md   ← NON-NEGOTIABLE RULES — read first
├── specs/001-timeoff-request/
│   ├── spec.md                        ← single source of truth
│   ├── checklists/requirements.md
│   ├── plan-python.md                 ← FastAPI technical plan
│   ├── plan-java.md                   ← Spring Boot technical plan
│   ├── tasks-python.md                ← Python task list
│   └── tasks-java.md                  ← Java task list
├── impl-python/                       ← FastAPI implementation
├── impl-java/                         ← Spring Boot implementation
└── CLAUDE.md                          ← this file
```

---

## Constraints — always active

1. **Read `.specify/memory/constitution.md` before writing any code.** All six articles apply at all times.
2. **The spec (`specs/001-timeoff-request/spec.md`) contains no stack names.** Do not add any. Stack decisions live in `plan-*.md`.
3. **Implement one task at a time** from `tasks-python.md` or `tasks-java.md`. Run the verify step at the end of each task before proceeding.
4. **Do not add features outside the spec.** Authentication, real databases, notifications, and UI are all out of scope and will be rejected at review.
5. **Error responses are always `{ "error": "<CODE>", "message": "<text>" }`.** Never let a stack trace reach the client.

---

## Seed data (both stacks)

Both implementations pre-load the same three employees so demos look consistent:

| ID | Name | Starting balance |
|----|------|-----------------|
| EMP-001 | Alice Johnson | 20 days |
| EMP-002 | Bob Martinez | 20 days |
| EMP-003 | Carol White | 20 days |

---

## Ports

| Stack | Port |
|-------|------|
| Python / FastAPI | 8000 |
| Java / Spring Boot | 8080 |

---

## Quick-start commands

### Python
```bash
cd impl-python
pip install -r requirements.txt
uvicorn app.main:app --reload
pytest tests/ -v
```

### Java
```bash
cd impl-java
mvn spring-boot:run
mvn test
```

---

## Decisions log
*Add entries here when you resolve an ambiguity that isn't in the spec or plans.*

| Date | Decision | Rationale |
|------|----------|-----------|
| 2026-07-16 | Python: use module-level singletons for repo injection (no DI framework) | Keeps demo simpler; FastAPI DI is optional for this scope |
| 2026-07-16 | Java: plain `ConcurrentHashMap` repos, no Spring Data | In-memory only per constitution; Spring Data adds unnecessary complexity |
| 2026-07-16 | Both: working days = Mon–Fri only, no public holidays | Spec section 6 is explicit; deterministic and testable |
| 2026-07-16 | JSON casing: Python = snake_case, Java = camelCase | Idiomatic per stack; spec is silent on casing; noted in plan-java.md |

---

## Spec Kit commands (current names)

```
/speckit.constitution   — define/amend governing principles
/speckit.specify        — build spec from feature description
/speckit.clarify        — surface and resolve ambiguities
/speckit.plan           — create technical plan for a stack
/speckit.checklist      — validate requirements completeness
/speckit.tasks          — produce dependency-ordered task list
/speckit.analyze        — cross-artifact consistency check
/speckit.implement      — execute tasks (one at a time)
/speckit.converge       — verify all planned work is complete
```

> ⚠️ Deck note: slides 11–12 show the older names `/specify`, `/plan`, etc. The current toolkit uses `/speckit.*`. Acknowledge this in the presentation.
