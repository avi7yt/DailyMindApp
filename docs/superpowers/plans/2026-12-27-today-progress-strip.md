# Today progress strip Implementation Plan

**Goal:** Replace Today's quick-action buttons with a motivating progress card.
**Spec:** docs/superpowers/specs/2026-12-27-today-progress-strip-design.md

### Task 1: TodayProgress calculation
- Create `core/profile/TodayProgress.kt`: `data class TodayProgress(doneToday, total, streak, bestStreak)` with `visible`, `headline`, `streakLine`, `fraction`; `object TodayProgressCalculator { fun compute(tasks: List<TaskEntity>, now: ZonedDateTime): TodayProgress }` (streak/best from `WeekStatsCalculator`).
- Test `TodayProgressTest`: counts completed today regardless of due date; open due today in total; ignores deleted, cancelled, tomorrow; headline texts "5 to go today", "3 of 5 done today", "All 5 done today"; streak line "4-day streak · best 9" / "Start a new streak"; hidden when all zero.

### Task 2: Today screen
- `DashboardUiState.todayProgress`; computed in `buildUiState`.
- Remove `QuickActionsRow`, `actionIcon`, `DashboardQuickAction*`, `quickActionsFor`, and the four click params + nav wiring.
- Add `TodayProgressCard` under the header; tap → `onOpenProfileClick`.
- Verify: assembleDebug testDebugUnitTest, lint baseline 0 errors / 52 warnings, emulator look.
