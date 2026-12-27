# Category colours (habit-app look, piece 1 of 4)

Approved 2026-12-27. Order: 1 category colours, 2 progress ring, 3 check animation, 4 history grid.

## Why
Habit apps feel beautiful because colour carries meaning in the content while the frame stays quiet. DailyMind's rows were all grey; categories were plain text.

## Approaches
- A. Automatic (picked): each theme has 8 category colours; a category's name always maps to the same one. No setup; follows the theme.
- B. User picks per category: needs a task-category manager; stored event hex ignores the theme.
- C. A now, picking later if asked.

## Design
- 8 pairs per theme and mode: soft tile background + strong content colour, content on tile at 4.5:1 or more (ThemePalettesTest). None equals the theme's overdue or done colour.
- Name -> colour: trimmed, lower-cased, stable hash. Event categories use this too, not their stored hex.
- Tile: 36dp rounded square at the start of the row; icon for known role-default categories, else the first letter. No category: neutral tile with a list icon.
- Shown on Work task rows, Today priorities and schedule, Calendar list and day rows; editor category chips get a coloured dot.
- Unchanged: status badges, postmarks, row behaviour.
