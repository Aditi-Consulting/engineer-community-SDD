# Requirements Checklist — Feature 001
*Generated from spec.md. Each item maps to an acceptance criterion.*
*Check all boxes before moving to /speckit.tasks.*

## Completeness

- [x] Every user story has at least one acceptance criterion.
- [x] Every acceptance criterion is testable (Given/When/Then structure).
- [x] All state transitions are enumerated in the lifecycle diagram.
- [x] Working-day calculation rule is unambiguous and deterministic.
- [x] Out-of-scope items are explicitly declared.
- [x] No stack or framework names appear in this document.

## Consistency with constitution

- [x] No auth requirement contradicts Article VI out-of-scope.
- [x] Error contract (structured payload) is aligned with Article II.
- [x] State-machine exhaustiveness is aligned with Article IV.
- [x] Balance non-negativity rule is aligned with Article IV.
- [x] All transitions produce either a full commit or full rollback (Article IV).

## Open questions resolved during /speckit.clarify

| # | Question | Decision |
|---|----------|----------|
| 1 | What happens to balance when an APPROVED request is cancelled? | Balance is restored. AC-04-02. |
| 2 | Is the working-day count computed at submission or at approval? | At submission and stored. Section 7 (working_days field). |
| 3 | Can a manager cancel a request (not just approve/reject)? | No. Only the employee cancels. Actors section. |
| 4 | Does an overlap check include the request being submitted against itself? | N/A — a new request has no id yet. Check is against existing PENDING or APPROVED requests only. |
| 5 | What is the starting balance? Fixed or configurable? | Fixed at 20 days. Section 3. Configurable via environment variable is acceptable in the plan but not required. |
