# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

People who receive their work as messages: WhatsApp groups, emails, college or office notices. The app serves five roles equally, chosen at setup: Student, Freelancer, Startup founder, Employee / professional, and Team manager. No role is the primary design target; wording and defaults adapt per role.

Their situation: on a phone, between other things, with a pasted message or a notification in hand, needing to know what is due and when.

## Product Purpose

DailyMind turns the messages, emails and notices people receive into tasks, events and reminders, then reminds them at the right time. Success is that nothing pasted into the app is forgotten: every deadline becomes an item, and every reminder fires on time even when the app is closed.

## Positioning

The user does not type tasks in; they paste or share the message they already received, and the app extracts tasks, deadlines and meetings for review. A reminder app cannot claim this without the capture step, and an AI chat app cannot claim it without reliable on-device alarms and an offline task store.

## Operating Context

- Capture: paste or share a message into Inbox, review each suggestion, edit if needed, add with one tap.
- Today: date, daily briefing, priorities and quick actions.
- Work: tasks with subtasks, priority, status filters, search and sort.
- Calendar: month, week, day and agenda views of events and classes.
- Assistant: chat about the user's own tasks and events (in English or Hinglish), offering changes the user applies or dismisses.
- Profile and settings: role, timezone, theme, Google Calendar connection, sign-out.
- Used on Android phones, often in India (default timezone Asia/Kolkata), in light and dark themes.

## Capabilities and Constraints

- Native Android: Kotlin, Jetpack Compose, Material 3, Hilt, Room. Offline-first with background sync to a Node/Express backend.
- Exact alarms for reminders, rescheduled after reboot; notification actions.
- Google sign-in; optional two-way Google Calendar sync.
- AI (Gemini, with Groq as backup) runs server-side only.
- Bottom navigation with five destinations: Today, Calendar, Work, Inbox, Assistant. Profile opens from the avatar.
- Not available: iPhone app, web app. Pricing is undecided.

## Brand Commitments

- Name: DailyMind (keep).
- Everything else is open for replacement in the current redesign: colours, fonts and the app icon (owner decision, 2026-12-22).
- Voice: calm, short and plain. One idea per sentence. No hype.

## Evidence on Hand

- Product facts and privacy facts: `docs/website-brief.md`.
- No testimonials, user counts, ratings or press. Do not invent any.

## Product Principles

1. Capture beats typing: the fastest path is always paste or share, then review.
2. The user stays in control: AI suggests, the user confirms; nothing changes without a tap.
3. Reminders must arrive: reliability outranks decoration.
4. Works offline first, syncs quietly.
5. One product for every role: no role-specific look; wording adapts, the interface does not.

## Accessibility & Inclusion

- Text follows the system font size (sp units); layouts must survive 1.3x font scale.
- Light and dark themes are both first-class.
- Mixed English and Hinglish text in Assistant and captured messages.
