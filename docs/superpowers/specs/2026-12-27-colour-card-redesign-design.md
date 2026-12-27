# Colour-card redesign (whole app)

Approved by the owner on 2026-12-27, with option (a) for the week strip.

## Why

The owner shared five Dribbble references and wants DailyMind to feel as lively as habit and planner apps. They picked four traits from them:

- colourful task cards;
- a week date strip;
- a floating pill bar with a + button;
- a big friendly heading.

They also chose what to keep:

- the four colour themes;
- the automatic category colours;
- the progress ring and the Activity grid;
- postmark dates.

## Goals

- Task and event cards are filled with their category colour (`CategoryTone.container`), with text and icon in `CategoryTone.content`.
  - The postmark on a card uses the card's content colour. It turns red only when the item is urgent.
  - An item without a category stays a plain card.
- The light page is a soft tint, so cards stand off it. Cards and sheets get bigger radii: 20dp cards and 28dp sheets.
- Bottom bar:
  - The five tabs become icon-only, with the ink pill under the selected tab.
  - A separate round ink + button sits beside the bar and opens an Add sheet: New task, New event, Paste a message, Add a photo.
  - On Calendar, New event is listed first.
  - The + buttons inside Work and Calendar are removed.
- Today:
  - A greeting line ("Good morning, Akash").
  - A big heading, chosen in this order:
    1. "N tasks left today"
    2. "All done today"
    3. "N events today"
    4. "Nothing due today"
  - A Monday-first strip of the current week. Each day carries a mark for how many tasks and events it has.
  - Tapping a day other than today shows that day's tasks and events in place of the today sections, with a "Back to today" pill.
- Calendar's day agenda and Work's task rows use the same colour cards.
- Inbox, Assistant and Profile inherit the page tint, the radii and the bar. Their layout is unchanged.

## Non-goals

- No new data, no backend change, and no change to which items appear where.
- The month grid, the progress ring and the Activity grid keep their behaviour.

## Constraints

- Every category text colour reads at AA on its container.
- The urgent red and the postmark ink are tested at 3:1 or better on every category container in all 8 palettes.
- 48dp touch targets. Icon-only tabs keep their labels as content descriptions.
- Light and dark modes both work, in all four themes.

## Approaches considered

1. **Colour fill on the existing rows.** Chosen. It keeps the components and moves the colour from a 36dp tile to the whole card.
2. **New "card stack" component per screen.** Rejected: three copies of the same card.
3. **Keep white rows and add a coloured left bar.** Rejected: it doesn't give the colour-block look the owner asked for.

## Left to the builder

- Exact tint values per theme, as long as they pass the contrast test.
- The icons in the Add sheet.
- How the week strip draws its day marks.
