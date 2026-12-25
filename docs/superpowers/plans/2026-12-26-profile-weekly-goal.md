# Profile Weekly Goal Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a "Weekly goal" card to Profile: a user-set weekly target for tasks done, with progress, last week's result, and up to two "new best" lines.

**Architecture:** A pure calculator in `core/profile` turns tasks + the stored target into a `WeeklyGoalProgress`. The target lives in DataStore via `AppPreferencesRepository`. `ProfileViewModel` combines the two flows; a new `WeeklyGoalCard` composable renders it on `ProfileScreen`, below the Settings row.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Hilt, DataStore Preferences, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-26-profile-weekly-goal-design.md`

## Global Constraints

- Weeks run Monday to Sunday in the device time zone (`ZonedDateTime.now()`, as `WeekStatsCalculator` does).
- Counts tasks with `status == COMPLETED`, `completedAtEpochMs != null`, `deletedAtEpochMs == null`; due date ignored.
- Target range 1 to 100. Suggested target = average done per week over the last 4 full weeks, plus 1, at least 3 (round the average up).
- At most two new-best lines, order: best day, best week, longest streak.
- No red for being behind; no notifications; no badges; copy has no exclamation marks.
- Owner commits and pushes. Never run `git commit`/`git push`; every "Commit" step below means: stop with changes uncommitted.
- Build/verify from `android/` with `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"` and `~/.gradle/wrapper/dists/gradle-8.13-bin/5xuhj0ry160q40clulazy9h7d/gradle-8.13/bin/gradle`. Lint baseline: 0 errors, 52 warnings, 2 hints.

## Review Focus

- A new user with no completed tasks: no division by zero; suggestion is 3; no new-best lines.
- Monday morning with nothing done yet: progress 0 of N, last week's line still shown, no streak line from last week's run.
- A record set in an earlier week must not show this week ("only records set this week").
- Signing out and into another account on the same phone must not carry the previous goal over.
- Ties: equalling an earlier best day or week is not a "new best".

---

### Task 1: Weekly goal calculator

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/core/profile/WeeklyGoal.kt`
- Test: `android/app/src/test/java/com/dailymind/app/core/profile/WeeklyGoalCalculatorTest.kt`

**Interfaces:**
- Produces:
  - `data class WeeklyGoalProgress(val target: Int?, val doneThisWeek: Int, val lastWeekDone: Int?, val suggestedTarget: Int, val newBests: List<String>)` with `val reached: Boolean get() = target != null && doneThisWeek >= target` and `val remaining: Int get() = ((target ?: 0) - doneThisWeek).coerceAtLeast(0)`.
  - `object WeeklyGoalCalculator { fun compute(tasks: List<TaskEntity>, now: ZonedDateTime, target: Int?, goalSetWeekStart: LocalDate?): WeeklyGoalProgress }`
  - `lastWeekDone` is non-null only when `target != null && goalSetWeekStart != null && goalSetWeekStart < this week's Monday`.

- [ ] **Step 1: Write the failing tests.** Fixture: zone `Asia/Kolkata`, `now` = Saturday 2026-12-26 12:00 (week = Mon 21 Dec to Sun 27 Dec); helper `done(day, hour)` builds a COMPLETED task completed at that time.
  - `counts tasks completed this week whatever their due date` — done on 21, 23, 26 Dec plus one on 20 Dec, one deleted on 22 Dec → `doneThisWeek == 3`.
  - `suggests last four weeks average plus one, at least three` — weeks 23–29 Nov: 5, 30 Nov–6 Dec: 6, 7–13 Dec: 7, 14–20 Dec: 7 (avg 6.25, rounded up 7) → `suggestedTarget == 8`; no tasks at all → `3`.
  - `last week result shows only when the goal was set before this week` — 4 done in 14–20 Dec; `goalSetWeekStart = 2026-12-14` → `lastWeekDone == 4`; `goalSetWeekStart = 2026-12-21` → `null`; `target = null` → `null`.
  - `reached and remaining` — target 3, 3 done → `reached`, `remaining == 0`; target 5, 3 done → `remaining == 2`.
  - `new best day only when this week beats every earlier day` — 2 done on 10 Dec, 3 done on Tue 22 Dec → `newBests == listOf("New best: 3 tasks done on Tuesday")`; with 3 on 10 Dec instead → no day line (tie).
  - `new best week only when this week beats every earlier week` — 2 in 7–13 Dec, 3 this week → contains `"Best week yet: 3 tasks done"`; no earlier week with anything done → no week line.
  - `longest streak line needs at least three days, ending this week, beating an earlier run` — earlier run 1–2 Dec (2 days), current run 22–25 Dec (4 days) → contains `"Longest streak yet: 4 days"`; current run of 4 ending 20 Dec with nothing since → no streak line.
  - `at most two lines in order day, week, streak` — data where all three apply → exactly the day and week lines.

- [ ] **Step 2: Run to verify failure.** `gradle -q testDebugUnitTest --tests '*WeeklyGoalCalculatorTest*'` → FAIL, unresolved `WeeklyGoalCalculator`.

- [ ] **Step 3: Implement `WeeklyGoalCalculator.compute` in `WeeklyGoal.kt`.** Map completions to `LocalDate` in `now.zone`, only those `<= now`. Week start = `today.with(previousOrSame(MONDAY))`. Streak = maximal runs of consecutive done-days; the current run is the run containing today, or yesterday if today has nothing; it qualifies only if its last day `>= weekStart`, its length `>= 3`, and it is strictly longer than every other run. Day names via `DayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)`; singular "1 task" where the count is 1.

- [ ] **Step 4: Run to verify pass.** Same command → all PASS.

- [ ] **Step 5: Commit** (stop uncommitted, per Global Constraints).

### Task 2: Store the goal

**Files:**
- Modify: `android/app/src/main/java/com/dailymind/app/core/datastore/AppPreferencesRepository.kt` (data class at line 32, `Keys` at 85, mapper at ~108, `signOut()` at 243)

**Interfaces:**
- Produces:
  - `AppSessionPreferences.weeklyGoal: Int? = null` and `AppSessionPreferences.weeklyGoalSetWeekStart: LocalDate? = null`.
  - Keys `WEEKLY_GOAL = intPreferencesKey("weekly_goal")`, `WEEKLY_GOAL_SET_WEEK = longPreferencesKey("weekly_goal_set_week")` (epoch day of that Monday).
  - `suspend fun setWeeklyGoal(target: Int?, weekStart: LocalDate)` — `null` removes both keys; a non-null value is coerced to 1..100; the set-week key is written only if it was absent (editing the number keeps the original week).
  - `signOut()` also removes both keys.

- [ ] **Step 1: Add the fields, keys, mapping, `setWeeklyGoal`, and the `signOut()` removals.**
- [ ] **Step 2: Build.** `gradle -q assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** (stop uncommitted).

### Task 3: Card on Profile

**Files:**
- Create: `android/app/src/main/java/com/dailymind/app/feature/profile/WeeklyGoalCard.kt`
- Modify: `android/app/src/main/java/com/dailymind/app/feature/profile/ProfileViewModel.kt` (next to `weekStats`)
- Modify: `android/app/src/main/java/com/dailymind/app/feature/profile/ProfileScreen.kt` (`ProfileScreen` params; place card right after the Settings `SettingsGroup`)
- Modify: `android/app/src/main/java/com/dailymind/app/navigation/DailyMindNav.kt` (`ProfileScreen(` call, ~line 418)

**Interfaces:**
- Consumes: `WeeklyGoalCalculator.compute`, `WeeklyGoalProgress` (Task 1); `preferencesFlow`, `setWeeklyGoal` (Task 2).
- Produces:
  - `ProfileViewModel.weeklyGoal: StateFlow<WeeklyGoalProgress>` = `combine(observeTasks(), preferencesFlow)`; initial `WeeklyGoalProgress(null, 0, null, 3, emptyList())`.
  - `ProfileViewModel.setWeeklyGoal(target: Int?)` — passes this week's Monday.
  - `@Composable fun WeeklyGoalCard(progress: WeeklyGoalProgress, onSetGoal: (Int?) -> Unit, modifier: Modifier = Modifier)`.
  - `ProfileScreen(..., weeklyGoal: WeeklyGoalProgress, onSetWeeklyGoal: (Int?) -> Unit, ...)`.

- [ ] **Step 1: Build `WeeklyGoalCard`.** Section title "Weekly goal" (`SettingsSectionTitle`) with a "Edit" `TextButton` when a goal exists; content in `DailyMindCard`. Exact copy:
  - No goal: body "Set a weekly goal for tasks done. Based on your last 4 weeks, try $suggested." Primary button "Set goal of $suggested", text button "Choose another number" (opens the dialog preset to the suggestion).
  - Goal, not reached: "$done of $target tasks done" (tabular figures, `.tabular()` from `WeekStatsCard.kt`), progress bar (8dp, `primary` fill on `outlineVariant` track, rounded 4dp), trailing "$remaining to go".
  - Goal reached: "Goal reached · $done of $target" in `DailyMindTheme.colors.success`, bar full in success.
  - Under it when `lastWeekDone != null`: "Last week: $lastWeekDone of $target" (muted).
  - New bests: divider then each line in `bodyMedium`, leading `Lucide.Trophy` icon 16dp, muted tint.
  - Dialog (`AlertDialog`): title "Weekly goal", −/+ `IconButton`s (labels "Fewer", "More") around the number (1..100), confirm "Save", dismiss "Cancel", and a "Remove goal" `TextButton` in error colour shown only when a goal exists.
  - Merged semantics on the progress row: "$done of $target tasks done this week".
- [ ] **Step 2: Add `weeklyGoal` and `setWeeklyGoal` to `ProfileViewModel`; add the params to `ProfileScreen` and render the card after the Settings group; wire both in `DailyMindNav`.**
- [ ] **Step 3: Verify.** `gradle -q assembleDebug testDebugUnitTest lintDebug` → build OK, all tests pass (count from `app/build/test-results/testDebugUnitTest/*.xml`), lint last line `0 errors, 52 warnings, 2 hints`.
- [ ] **Step 4: Commit** (stop uncommitted).
