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
Owner asks (2026-12-27): redesign the app from five Dribbble references. Their picks: colourful task cards, a week date strip, a floating pill bar with a + button, a big friendly heading. Kept: the four colour themes, category colours, progress ring and Activity grid, postmark dates. Week strip option (a): another day shows in place on Today.
Constraints: Material 3 components and navigation; edge-to-edge insets; 48dp targets; sp type following font scale; light and dark both first-class in all four themes; no feature or order changes.

## Direction contract

THESIS: Every task and event is a block of its own category's colour, stamped with its postmark, on a calm tinted page. It refuses the category's white checklist and the single-accent grey screen.

OWN-WORLD: Softly tinted light page (Ink #F6F7FB), white plain cards, category-colour cards with their own ink for text, icon and postmark, post-box red only for urgent. Inter throughout, Barlow Condensed inside the postmark. 20dp cards, 28dp sheets, pill buttons, no card shadows; the floating icon bar and ink + button are the only raised things.

STORY: The user opens Today, reads "Good morning" and how many tasks are left, scans this week's strip for busy days, taps one to see it in place, ticks things off on Work, checks Calendar's day as colour cards, and adds anything new from the + button.

FIRST VIEWPORT: Today: greeting line and a displaySmall heading with the avatar at right; the seven-day pill strip; the progress ring card; then "Important", "Priorities" and "Today's schedule" as stacked colour cards with postmarks in the right column. Bottom: icon-only floating pill bar with a round ink + beside it.

FORM: seed: none (pinned): "Colourful task cards, Week date strip, Floating pill nav with +, Big friendly heading"; kept "The 4 colour themes, Category colours, Progress ring + Activity grid, Postmark dates".

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
