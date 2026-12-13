# Spec-Driven Development (SDD) Rule

Follow Spec-Driven Development for all new features and significant changes in this repository:

1. **Check the Spec First:** Before writing or modifying feature code, read the relevant `spec.md`, `plan.md`, and `tasks.md` under `docs/specs/<nnn>-<feature>/`.
2. **No Unspecced Changes:** Do not invent requirements or deviate from `spec.md`. If a requirement or edge case is missing or needs to change, update `spec.md` (and `plan.md` if needed) first.
3. **Follow the Sequence:**
   - `spec.md` (what & why) -> `plan.md` (how) -> `tasks.md` (checklist) -> Implementation.
4. **Verify Against Acceptance Criteria:** Every completed task must be verified against the `AC-*` acceptance criteria in `spec.md` before marking `[x]` in `tasks.md`.
