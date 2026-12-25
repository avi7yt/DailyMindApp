# Profile: weekly goal and new bests

Approved by the owner on 2026-12-26.

## Intent

Profile should leave people feeling motivated to keep going. "Your stats" and "Months" show progress as numbers to read; this adds a target the user sets for themselves and a short note when they beat their own record.

## Approaches considered

- **A. Goal you set:** a weekly target with progress. Personal and earned; needs a little setup, and a bad target stops motivating.
- **B. Wins the app notices:** "new best" lines from real activity. No setup and never negative; silent in a quiet week.
- **C. Collectable milestones (badges):** something to look forward to, but game-like against DailyMind's calm voice, and stale once collected.

**Picked: A plus B's new-best lines.** Both rest only on what the user actually did.

## Design

- **Placement:** a new "Weekly goal" card on Profile, below the Settings row and above "Your stats". Existing order unchanged.
- **What counts:** tasks completed Monday to Sunday (the user's time zone), any due date. Deleted tasks never count.
- **No goal yet:** the card invites setting one and suggests a number: average done per week over the last 4 full weeks, plus 1, at least 3. One tap sets it; or pick another number.
- **With a goal:** "11 of 15 tasks done", a progress bar, "4 to go". Under it, last week's result ("Last week: 13 of 15") when there was a goal last week.
- **Reached:** the line turns green and reads "Goal reached · 17 of 15".
- **Edit:** an Edit action opens a small dialog with − / + (1 to 100), Save, and Remove goal.
- **New bests:** up to two lines, only for records set this week: most tasks done in one day (ever), most done in a week (ever, this week beating every earlier week), longest streak (current streak equals the best, at least 3 days). Nothing is shown when none apply. Earlier history has to exist for a "best" to mean something: a record needs at least one earlier day / week with something done to beat.
- **Storage:** the goal (number, and the week it was set) lives in the app's local preferences (DataStore), not on the server; a new phone starts without one. Last week's result uses the goal as it stands now.

## Non-goals

Notifications or reminders about the goal, badges, goals for events, server sync of the goal.

## Anti-goals

Anything that scolds (no red for "behind"), hype copy, or game styling.

## Left to the builder

Exact copy beyond the lines above, the dialog layout, and tests for the counting and the new-best rules.
