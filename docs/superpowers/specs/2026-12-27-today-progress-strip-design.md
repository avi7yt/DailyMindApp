# Today progress strip (replaces the quick-action buttons)

Approved 2026-12-27.

## Why
The buttons at the top of Today repeated the bottom bar (Assistant) and the add buttons on Work and Calendar, and their icons looked cluttered. People should open Today and see how their day is going, in a way that keeps them going.

## What
- Remove the quick-action row (primary button + task and event icon buttons) and its code.
- In its place, a quiet card under the date header:
  - Main line: "3 of 5 done today" with a thin progress bar (accent fill).
  - Nothing done yet: "5 to go today", empty bar. Everything done: "All 5 done today", full bar.
  - Second line: "4-day streak · best 9"; when the streak is 0: "Start a new streak".
  - Hidden when nothing is due today, nothing is done today and the streak is 0.
  - Tapping the card opens Profile (full stats).
- No icons, no extra colors.

## Definitions
- Done today: tasks completed today (any due date), not deleted.
- Total: done today + open (to do or in progress) tasks due today.
- Streak and best: the same as Profile (`WeekStatsCalculator`): a streak isn't broken until today ends.

## Approach
Computed on the phone from the same task flow Today already observes, with a small pure function next to `WeekStatsCalculator`. Rejected: a server endpoint (more code, breaks offline); reusing ProfileViewModel (only alive while Profile is open).

## Non-goals
No goals or targets, no celebrations or animation, no change to Work, Calendar or Assistant.
