---
version: 1
slug: "android"
primary_target: "android"
related_targets: []
---

# Surface brief: DailyMind Android app (all screens)

Scope: the whole Android app shell and screens: navigation bar, Today, Calendar, Work, Inbox, Assistant, Profile and Settings.
Mode: operate.
Audience and job: see PRODUCT.md (five roles equally; capture messages, see what is due, act on it).
Owner asks: refine layout, redesign Calendar, a modern navigation bar, smooth scrolling, consistent font sizes, a new theme colour. Only the name DailyMind is kept.
Constraints: Material 3 components and navigation; edge-to-edge insets; 48dp targets; sp type following font scale; light and dark both first-class; no feature or order changes.

## Direction contract

> Superseded in part (2026-12-26): the app shell now uses the plain page from DESIGN.md (2026-12-23), not the inland-blue shell described below. The postmark signature, slips and red-only-for-urgent still hold. The sign-in screen's letter-blue sheet is the one approved exception; see its own brief.

THESIS: DailyMind's screens are an inland letter: everything that arrives gets written on one pale blue sheet, and every deadline is stamped on it like a postmark. It refuses the category's white list with a coloured checkbox and a greeting headline.

OWN-WORLD: Inland-letter blue ground for the shell (top area and navigation bar), paper-white slips for items, deep postmark ink (#1E2B5C family) for text and the primary action, post-box red only for urgent or overdue. Dark theme: night-ink blue ground, the same roles inverted. Inter for all UI text (Devanagari falls back to the system Noto font; replaced Hind 2026-12-23), Barlow Condensed only inside the postmark. Hairline borders at about 10% ink, radii 12dp slips and controls.

STORY: The user opens Today and reads the date as the title, then what is due, each with its postmark; pastes a message, reviews suggestions, adds them; checks Calendar's month sheet, where each day cell shows real marks for its items; moves between five tabs with a calm, consistent bar.

FIRST VIEWPORT: Today: blue top region with weekday above a large light date title, the briefing line, one ink primary button "Paste a message" plus task and event buttons; below on the page ground, "Due today" and "Coming up" sections of white slips, each slip with title, meta line and a round postmark (date over time, slightly rotated, red when urgent) aligned in one right-hand column. Inland-blue Material navigation bar with an ink pill on the selected tab.

FORM: Inland letter (India Post inland letter card and circular postmark), grounded candidate 3 of 7, seed:6fbba9b8a763f5b8. Raises: fixed right-hand due column (from split-flap board); strict 4dp grid and month grid hairlines (from grid poster); date as large light title (from metro tiles); dense real marks in month cells (from event catalog).

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
