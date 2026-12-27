# Colour themes: Ink, Paper, Sage, Plum

Approved 2026-12-27.

## Why
People want to make the app feel like theirs. Each theme is completely different (buttons, selected states, chips, bars, postmarks and status badges), while staying calm and in control.

## What
- Four colour themes, Ink the default: Ink (navy on white), Paper (espresso on cream), Sage (forest on green-white), Plum (plum on lavender-white).
- Each has its own light and dark palette and works with the existing System / Light / Dark switch.
- Each theme has its own status colours (done, active/due today, in progress, overdue). Inside a theme they stay distinct, and overdue is always the strongest.
- Chosen in Settings, in the Theme dialog: Light / Dark / System plus four swatches. Applies at once and is saved on the device.
- The sign-in screen always uses Ink.

## Rules
- Every text pair passes WCAG AA (4.5:1) in all eight palettes, enforced by a unit test: text and muted text on page, card and muted; text on primary; primary as text on card; each badge tone on its container; overdue and success as text on card.
- Screens keep reading roles only; no screen code changes per theme.

## Approaches
- Picked: palettes as data in the design system, chosen by a ColorTheme preference, feeding MaterialTheme and DailyMindTheme.colors.
- Rejected: Android dynamic colour (Material You) - ignores the chosen look and the status rules; per-screen colour switches - against the one-theme rule.

## Unchanged
Fonts, shapes, spacing, error colour for failures, app icon and splash.
