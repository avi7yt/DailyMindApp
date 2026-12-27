---
name: DailyMind
description: Android assistant that turns messages and photos into tasks and events; shadcn/ui structure with ink-tinted neutrals, an ink primary and postmark due dates.
colors:
  ink: "#2F4494"
  on-ink: "#FFFFFF"
  ink-tint: "#EEF1F8"
  muted: "#ECEFF6"
  page: "#F6F7FB"
  card: "#FFFFFF"
  text: "#0F172A"
  ink-muted: "#55627C"
  hairline: "#E1E5EF"
  outline: "#8593A8"
  postbox-red: "#C8102E"
  postbox-red-container: "#FBE3E6"
  error: "#B3261E"
  success: "#1F7A4D"
  warning: "#9A5B00"
  info: "#1F5FA6"
  ink-dark: "#C9D8F0"
  on-ink-dark: "#12204A"
  ink-tint-dark: "#1E2A47"
  muted-dark: "#1A2336"
  page-dark: "#090E1A"
  card-dark: "#131C31"
  text-dark: "#F8FAFC"
  ink-muted-dark: "#9AA8BD"
  hairline-dark: "#2A3650"
  outline-dark: "#66758F"
  postbox-red-dark: "#FF8A8F"
  postbox-red-container-dark: "#5A1320"
  error-dark: "#FFB4AB"
typography:
  display:
    fontFamily: "Inter"
    fontSize: "30sp"
    fontWeight: 600
    lineHeight: "36sp"
    letterSpacing: "-0.7sp"
  headline:
    fontFamily: "Inter"
    fontSize: "24sp"
    fontWeight: 600
    lineHeight: "30sp"
    letterSpacing: "-0.45sp"
  title:
    fontFamily: "Inter"
    fontSize: "16sp"
    fontWeight: 600
    lineHeight: "22sp"
    letterSpacing: "-0.1sp"
  title-bar:
    fontFamily: "Inter"
    fontSize: "18sp"
    fontWeight: 600
    lineHeight: "24sp"
    letterSpacing: "-0.2sp"
  body:
    fontFamily: "Inter"
    fontSize: "16sp"
    fontWeight: 400
    lineHeight: "24sp"
  body-meta:
    fontFamily: "Inter"
    fontSize: "14sp"
    fontWeight: 400
    lineHeight: "20sp"
  label:
    fontFamily: "Inter"
    fontSize: "14sp"
    fontWeight: 500
    lineHeight: "20sp"
  postmark-date:
    fontFamily: "Barlow Condensed"
    fontSize: "13sp"
    fontWeight: 600
    lineHeight: "14sp"
    letterSpacing: "0.2sp"
    fontFeature: "tnum"
  postmark-time:
    fontFamily: "Barlow Condensed"
    fontSize: "12sp"
    fontWeight: 500
    lineHeight: "13sp"
    letterSpacing: "0.2sp"
    fontFeature: "tnum"
rounded:
  xs: "8dp"
  sm: "12dp"
  md: "20dp"
  lg: "20dp"
  xl: "28dp"
  pill: "50%"
spacing:
  xxs: "4dp"
  xs: "8dp"
  sm: "12dp"
  md: "16dp"
  lg: "24dp"
  xl: "32dp"
  xxl: "48dp"
components:
  card:
    backgroundColor: "{colors.card}"
    textColor: "{colors.text}"
    rounded: "{rounded.md}"
    padding: "10dp 12dp 10dp 16dp"
    height: "64dp"
  postmark:
    textColor: "{colors.ink}"
    typography: "{typography.postmark-date}"
    size: "56dp"
  postmark-urgent:
    textColor: "{colors.postbox-red}"
  button-primary:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.on-ink}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    height: "48dp"
  button-outline:
    backgroundColor: "{colors.card}"
    textColor: "{colors.text}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    height: "48dp"
  tabs:
    backgroundColor: "{colors.muted}"
    textColor: "{colors.ink-muted}"
    rounded: "{rounded.md}"
    height: "48dp"
  tabs-selected:
    backgroundColor: "{colors.card}"
    textColor: "{colors.text}"
    rounded: "{rounded.sm}"
  nav-bar:
    backgroundColor: "{colors.page}"
    textColor: "{colors.ink-muted}"
  nav-indicator:
    backgroundColor: "{colors.muted}"
    textColor: "{colors.ink}"
    rounded: "{rounded.pill}"
  top-bar:
    backgroundColor: "{colors.page}"
    textColor: "{colors.text}"
    typography: "{typography.headline}"
  day-cell-selected:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.on-ink}"
    rounded: "{rounded.sm}"
    height: "48dp"
---

# Design System: DailyMind

Source of truth is the Kotlin: `designsystem/theme/{Color,Type,Shape,Theme}.kt`, `designsystem/component/`, `navigation/DailyMindNav.kt`. If this file disagrees with the code, the code wins and this file is stale.

## Overview

shadcn/ui structure, built with Jetpack Compose and Material 3: a plain page, bordered cards, outlined controls, neutrals tinted faintly toward the ink, and one solid primary. Two things are DailyMind's own: the ink primary, and the postmark that stamps due dates and start times. The feeling is calm and in control, made lively by colour cards: every task and event is a block of its category's colour on a softly tinted page (2026-12-27, from the owner's Dribbble references). (Replaces the "Inland Letter" blue shell, 2026-12-22. Ink brightened from #1E2B5C so it reads as navy beside the text, and Slate neutrals tinted, 2026-12-27.)

## Colors

Three layers: primitives in `Color.kt`, semantic roles in `Theme.kt`, components read the roles. Never write a hex in a screen.

| shadcn role | Compose role | Light | Dark |
|---|---|---|---|
| background | `background`, `surface` | #F6F7FB | #090E1A |
| card | `DailyMindTheme.colors.cardSurface` | #FFFFFF | #131C31 |
| muted | `surfaceContainer` | #ECEFF6 | #1A2336 |
| popover (dialogs) | `surfaceContainerHigh` | #FFFFFF | #172036 |
| border | `outlineVariant`, `cardBorder` | #E1E5EF | #2A3650 |
| input border | `outline` at 55% | #8593A8 | #66758F |
| foreground | `onSurface` | #0F172A | #F8FAFC |
| muted-foreground | `onSurfaceVariant` | #55627C | #9AA8BD |
| primary | `primary` | #2F4494 | #C9D8F0 |

- **Post-box red** (`tertiary`): only a task that is overdue or Urgent. Failures and destructive actions use `error`.
- Status colours (success, warning, info) come from `DailyMindTheme.colors`.
- **Green for a finished day**: success marks progress worth noticing (a completed day on Today's progress card, a running streak), alongside its status use. Never decoration.
- **Sign-in exception**: the sign-in screen's top sheet is `primaryContainer` (letter blue), the one full-width tinted surface in the app. It frames the example reminder; keep it there only.
- The app icon strokes and the light splash mark use the ink #2F4494 (dark splash: #C9D8F0). They stay Ink whatever colour theme is chosen.

## Colour themes

Four themes, chosen in Settings > Theme (swatches above Light / Dark / System), saved on the device. Ink is the default; the sign-in screen always uses Ink. Palettes live in `designsystem/theme/Palettes.kt`; Ink's values are the table above.

| Theme | Main | Page (light) | Done | Active | In progress | Overdue |
|---|---|---|---|---|---|---|
| Ink | navy #2F4494 | #F6F7FB | green | amber | blue | red |
| Paper | espresso #5B3A29 | cream #FAF7F1 | olive | mustard | slate blue | brick |
| Sage | forest #2F6B55 | #F7F9F6 | deep teal | ochre | steel blue | terracotta |
| Plum | plum #6A4A7E | #F9F8FB | soft teal | honey | indigo | deep rose |

- Each has its own dark palette (Paper warm charcoal, Sage deep forest, Plum aubergine).
- Status colours belong to the theme, so badges recolour with it. Inside a theme they stay distinct; overdue is the strongest. Failures (`error`) are the same in every theme.
- Light pages are tinted in every theme so white cards stand off them (tested).
- `ThemePalettesTest` holds every text pair, badge and status at 4.5:1 or more in all eight palettes, and the urgent red at 3:1 or more on every category colour. A new colour that fails it fails the build.
- Screens read roles only; never reference a palette's hex.

## Typography

Inter (static 400/500/600 TTFs in `res/font`, OFL licence in `android/third_party/fonts`) for all UI text; Devanagari falls back to the system Noto font. Barlow Condensed only inside the postmark. Headings are SemiBold with negative tracking that loosens as size drops (display −1.0sp to title 0); text 12sp and below gets slight positive tracking. Body Regular, controls Medium, never Bold. (Replaced Hind, 2026-12-23.) Tab titles use headlineMedium, pushed screens titleLarge, section heads titleMedium. Every Text uses a typography role.

## Layout

- Spacing from `DailyMindSpacing` (4dp grid). Gutters 16dp, sections 24dp apart.
- Five tabs: Today, Calendar, Work, Inbox, Assistant, held in one `HorizontalPager`: **swipe left or right to change tab**. Back from any tab returns to Today. Every tab shows the profile avatar at the top right. **Settings is reached from Profile**; tabs carry no gear.
- **Connected apps live in Settings** (`ConnectedAppsGroup`), not on Today or Profile.
- Content scrolls behind the floating tab bar: add `LocalBottomBarInset.current` to the bottom padding of every tab's scroll content and floating button.
- A horizontally scrolling row inside a tab (filter chips) takes `Modifier.keepHorizontalScroll()` before `horizontalScroll`, so reaching its end never switches tabs.
- **No reload buttons.** Today, Calendar and Work use `PullToRefreshBox`.
- Touch targets at least 48dp.

## Elevation and shape

Flat: no card shadow. Plain cards keep a 1dp hairline; colour cards have none. Two raised elements: the floating tab bar and the + button beside it (6dp). Inputs, tabs and chips 12dp (`ButtonShape`), primary and secondary buttons are pills (`PillShape`), cards 20dp, dialogs and sheets 28dp.

## Components

- **DailyMindCard**: one bordered card. **DailyMindListCard**: rows joined in one card with hairlines, for lists that are not tasks or events (Important, Recent information, Calendar's "Tasks due").
- **ColourCard** (`ColourCard.kt`): every task and event on Today, Work and Calendar is its own card, 8dp apart, filled with its category's colour (`CategoryTone.container`); title (bodyLarge SemiBold), meta line, icon and postmark all in `CategoryTone.content`. The category icon or letter sits in a 40dp circle of card colour at 60%. Min 72dp, 20dp corners. An item without a category is a plain card (card colour, hairline, normal text colours). Finished and cancelled items fade; red meta text is used only on plain cards, on colour the postmark carries urgency. Work keeps its checkbox (tinted with the card's ink), status badge and long-press menu inside the card.
- **Postmark**: only for a due date or start time. On a colour card it takes the card's ink (`color`); urgent is always post-box red.
- **Buttons**: `DailyMindPrimaryButton` (solid ink, one per view) and `DailyMindSecondaryButton` (outline). Text buttons for section actions.
- **DailyMindTabs**: muted track, selected tab raised on card colour. Used for Calendar views.
- **DailyMindFilterChip**: outlined; solid ink when selected.
- **DailyMindBadge** (`DailyMindBadge.kt`): the only status/label pill. Tinted container, 6dp corners, 22dp min height, labelMedium, optional 6dp dot. Six tones from `BadgeTone`: Neutral (to do, cancelled, plain labels), Accent (upcoming, AI suggestion), Info (in progress), Success (done), Warning (active, due today), Danger (overdue; post-box red). Task statuses map through `TaskDisplayStatus.tone`; never invent a colour per screen.
- **CategoryTile** (`CategoryTile.kt`): 36dp rounded square (10dp corners), now used where a category needs a mark outside a colour card. Each theme has 8 category colours (`DailyMindTheme.colors.categories`, tile + content pair, AA-tested, never the theme's done or overdue colour). A category's name picks its colour (trimmed, case-insensitive, stable hash), so the same category matches everywhere and follows the theme. Role-default categories show an icon, others their first letter; no category shows a neutral tile with a list icon. Finished or cancelled rows fade the tile to 50%. Editor category chips carry a `CategoryDot`. Stored event-category hex values are ignored.
- **Category suggestions**: task and event editors offer quick-pick chips: the user's own categories first, then role defaults from `RoleCategoryDefaults` (`core/profile/WorkProfile.kt`), max 8. Nothing is created until a chip is picked and saved.
- **Inputs**: `OutlinedTextField` with `DailyMindFieldDefaults.outlinedColors()`; search is `DailyMindSearchField`.
- **DailyMindEmptyState**: `DailyMindIconTile`, title, one sentence, optional outline action. A filtered list with no results offers to clear the filter.
- **FloatingTabBar**: a rounded pill (64dp, max 420dp wide) floating 12dp above the system bar, card colour, hairline border, soft neutral shadow, **icons only** (22dp; each tab's label is its spoken name). Beside it, 10dp apart, the **+ button** (`AddButton`): a 64dp ink circle that opens the **Add sheet** (`navigation/AddSheet.kt`): New task, New event, Paste a message (sends the clipboard to the Assistant), Add a photo (opens the Assistant's photo picker). On Calendar, New event is first. Work and Calendar have no floating create buttons of their own. An ink pill sits under the selected tab and follows the swipe finger exactly; on a jump (tapping a far tab, Back to Today) it springs there instead, and a new drag interrupts the spring. Labels are drawn twice, white ones clipped to the pill, and the pill position is read only in layout and draw, so swiping never recomposes the bar. Hidden on pushed screens and while the keyboard is open.
- **Today header**: a greeting line ("Good morning, Akash", titleMedium muted) over a big heading (displaySmall): "3 tasks left today", then "All done today", "2 events today", "Nothing due today", in that order. The owner chose a greeting, overriding the earlier no-greeting rule. Avatar 44dp at the right.
- **Week strip** (Today, under the header): the Monday-first current week as seven pills (min 72dp tall): short weekday, date, and up to three dots for that day's tasks due and events. Today is outlined in the ink; the picked day is filled with it. Tapping another day replaces Today's sections with that day's events and tasks as colour cards under its name ("Tomorrow", "Sunday 3 January") and a "Back to today" button; the progress card hides meanwhile. Tapping today goes back. Logic in `TodayWeek.kt`.
- **Today progress card** (Today, under the week strip): a 56dp ring (6dp stroke, theme main colour on a hairline track, "3/5" inside) beside "3 of 5 done today" and "4-day streak · best 9". Never "0 of N": a fresh day reads "5 to go today"; a broken streak reads "Start a new streak". When the day is done the ring turns the done colour and shows a check; the streak line is green while a streak runs. Hidden when nothing is due, done or running. Tapping it opens Profile.
- **Your stats** (Profile): tasks done over 7 or 30 days with a daily chart, on time, streak and overdue, status mix and top categories. Today has no quick-action buttons; creating lives behind the + button.
- **Activity** (Profile, between Your stats and Months; `ActivityCard.kt`): 16 Monday-first weeks, one 3dp-rounded square per day, shaded in four steps of the theme's done colour (none, 30%, 60%, full), scaled to the busiest day. Today has an outline. A tap selects a day ("Tue 24 Dec · 3 done" and an Open day button); a second tap opens it in Calendar. Squares are smaller than 48dp by design, so the Open day button is the full-size way in.
- **Calendar**: selected day is an ink tile, today a muted tile, up to three event marks. Search shows in List view.

## Motion

Defined in `DailyMindNav.kt`: pushed screens slide and fade (300ms), tabs slide with the pager and follow the finger, buttons press to 98%. Completion moments: ticking a task on Work pops its category circle (1 → 1.15 → 1, 250ms) with a light haptic; Today's ring fills to its new value (600ms ease-out), and when the last task is done it turns the done colour and the check scales in (after 450ms). No confetti, no looping motion. All of it follows the system animation scale, so 'remove animations' turns it off.

## Known gaps

- Month cells mark events only, not tasks.
- Material icons remain in `DailyMindComponents.kt`, Auth, Onboarding and Profile setup; new work uses Lucide.
