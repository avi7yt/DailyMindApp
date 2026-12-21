# DailyMind — website brief

Use this to build the marketing website and legal pages for DailyMind. Everything under
"Available now" exists in the app today. Do not present anything under "Coming later" as
available. Items in [square brackets] are placeholders the owner must fill in.

## The product in one line

DailyMind turns the messages, emails and notices you receive into tasks, events and reminders,
then reminds you at the right time.

## Short description (for the hero / app store)

Paste or share any message (a WhatsApp chat, an email, a college or office notice) and
DailyMind's AI finds the tasks, deadlines and meetings in it. You review each suggestion, fix it
if needed, and add it with one tap. Every morning you get a short briefing of your day, and
reminders arrive on time even when the app is closed.

## Status and platform

- Android app, in testing. Coming to Google Play: [Play Store link].
- No iPhone app and no web app yet.
- Free during testing. [Decide pricing before launch.]

## Who it's for

The user picks a role at setup; the app adapts its wording and defaults:

| Role | Focus |
|---|---|
| Student | Classes, assignments, exams and project deadlines |
| Freelancer | Client deliverables, responses, meetings and invoices |
| Startup founder | Milestones, critical decisions, blockers and team commitments |
| Employee / professional | Assigned work, approvals, meetings and follow-ups |
| Team manager | Team workload, delayed deliverables, milestones and risks |

## Available now

### 1. AI capture (Inbox): the main feature
- Share text into DailyMind from any app (Share → DailyMind), or paste it into the Inbox.
- AI reads it and suggests tasks, events, deadlines and reminders, with dates and times worked
  out from words like "tomorrow", "next Friday" or "kal 3 baje" (Hinglish works).
- Nothing is saved automatically. Each suggestion has **Add**, **Edit** and **Dismiss**.
- **Edit** lets you fix the title, type, date, time, priority and notes before adding.
- Warnings on suggestions: "Check: no year given", "Overlaps an event", "Already in your tasks".
- Skips pure information ("office closed on 25th") and items meant for other people.
- "Pause AI" switch turns capture off completely.
- Optional "New tasks found" notification when results arrive while you're in another app.

### 2. Today
- Greeting, date and a one-line summary ("Nothing due today · 8 tasks coming up").
- Priorities list (overdue first, then today, then upcoming) and today's schedule.
- Quick buttons to add a task or event, pull down to refresh.

### 3. Work (tasks)
- Tasks with priority (Low, Medium, High, Urgent), status, due date with or without a time,
  categories and subtasks.
- Overdue tasks are highlighted.

### 4. Calendar
- Events with start and end times or all-day, location and category.
- Optional two-way sync with your main Google Calendar: events you add, change or delete in
  either place show up in both (from a month back to six months ahead). Turn it on or off any
  time in Profile → Connected apps.

### 5. Reminders that actually arrive
- Notifications at the exact time, even when the app is closed or the phone was restarted.
- Built to survive aggressive battery savers on phones such as vivo.
- **Done** and **Snooze 10 min** buttons on the notification.
- Sensible defaults for AI-added items: 30 minutes before a meeting, 1 hour before a timed task,
  9 AM on the day for date-only tasks.

### 6. Daily briefing
- One notification each morning at a time you choose (8:00 by default): today's events and
  tasks, the next thing coming up, overdue count and suggestions waiting in the Inbox.
- Works offline. Tap to open Today.

### 7. Assistant
- Ask about your own tasks and calendar in plain words: "What's due this week?", "Plan my day",
  "Am I free tomorrow afternoon?". Works in English, Hindi and Hinglish.
- Ask for changes ("move the report to Friday 5 PM", "add a task to call mom tomorrow"): the
  assistant proposes them and nothing changes until you tap Apply.
- Answers come only from your own items; it doesn't make things up or browse the web.

### 8. Works offline, syncs across devices
- Everything is saved on the phone first and syncs to your account when online.

### 9. Profile and settings
- Profile photo (stays on the phone), name and role.
- Light, dark or system theme. Work hours. Briefing time.
- Notification switches, including "Hide on lock screen".
- "What DailyMind reads" page explaining data access.
- Export all your data as a file. Delete your account and all its data from inside the app.

## Coming later (do not advertise as available)

- Connecting Gmail and Notion.
- iPhone app.

## Privacy and data (facts for the Privacy Policy)

Write the policy from these facts only. Have it reviewed before launch.

- **Sign-in:** Google account only. DailyMind receives your name, email address, Google account
  ID and the link to your Google profile picture.
- **What is stored on our server:** your account details above; your tasks, subtasks, events,
  reminders and preferences; the text you submit to AI capture and the AI's suggestions; for each
  signed-in device, its platform, device name and sign-in session; and a basic security log of
  account actions. A profile photo you pick inside the app stays on your phone and is not
  uploaded.
- **Google Calendar (only if you connect it):** DailyMind asks Google for permission to view and
  edit events in your calendars (`calendar.events`). The server stores an encrypted Google access
  token and copies of the events from your main calendar (a month back to six months ahead), and
  writes your DailyMind events into that calendar. Disconnecting revokes the access and removes
  the copied Google events from DailyMind. DailyMind's use of data from Google APIs follows the
  Google API Services User Data Policy, including the Limited Use requirements.
- **What DailyMind does not do:** it never reads WhatsApp, Gmail, SMS or other apps on its own.
  It only sees text you choose to paste or share into it.
- **AI processing:** text you submit to AI capture is sent to Google's Gemini API to extract the
  suggestions. When you ask the Assistant a question, your question, the recent chat, and a list of
  your tasks (open, plus those completed in the last 7 days) and events (last 7 days to next 30 days)
  are sent to the Gemini API to answer it. Assistant chats are not stored on our server. [During testing this uses Gemini's free tier, under which Google may use submitted
  content to improve its products. State this clearly, or switch to a paid plan before launch and
  update this line.]
- **Where data is stored:** application server on Render (Singapore region); database on Neon
  Postgres (AWS, Singapore region).
- **Security:** all traffic between the app and the server uses HTTPS. Each account can only
  access its own data.
- **On-device permissions:** notifications (reminders, briefing, new tasks found) and "Alarms &
  reminders" (so reminders fire on time).
- **Your controls:** export your data at any time; delete your account in Settings → Delete
  account, which permanently deletes your account and all its data from our server.
- **Ads and selling data:** [owner to decide and state].
- **Children:** [owner to decide minimum age].
- **Contact for privacy requests:** [support email].

## Pages the website needs

1. **Home**: hero (one-line pitch + short description), how it works in 3 steps
   (Share a message → Review the suggestions → Get reminded), feature sections, roles, a privacy
   note ("only reads what you share"), Play Store button ([coming soon] until live).
2. **Privacy Policy**: from the facts above. Required by Google Play.
3. **Terms of Service**: [owner's legal entity, country/jurisdiction].
4. **Delete your account**: required by Google Play. Explain: open the app → Profile →
   Settings → Delete account → confirm. All data is removed from our server. If you can't open
   the app, email [support email] from your account's email address.
5. **Support / Contact**: [support email], short FAQ (Why didn't my reminder arrive? → allow
   notifications and "Alarms & reminders"; turn off battery restrictions for DailyMind).

The app's Settings screen will link to the Privacy Policy, Terms and support email, so keep those
URLs stable (for example /privacy, /terms, /delete-account, /support).

## Brand

- **Name:** DailyMind
- **Look:** "Inland letter". Pale letter-blue shell, paper-white slips with ink hairlines, no
  shadows. Post-box red appears only for urgent or overdue items.
- **App icon:** a round postmark in ink (#1E2B5C): outer ring, thin inner ring and a check mark,
  tilted slightly, on flat letter blue (#DCE8F2). No gradient, no sparkle.
- **Signature:** dates are stamped as a small, slightly rotated round postmark (date over time).
  Use it sparingly on the site, for example next to a sample task.
- **Primary colour (ink):** #1E2B5C (light) / #C9D8F0 (dark).
- **Urgent (post-box red):** #C8102E (light) / #FF8A8F (dark). Never decorative.
- **Light theme:** #F3F6F9 page, #DFE9F2 letter-blue bands, #FCFDFE slips, hairlines #D5DFEA,
  text #172347, secondary text #4A5888.
- **Dark theme:** #0C1424 night-ink page, #15213A bands, #111B2E slips, hairlines #223150,
  text #E6ECF5, secondary text #A3B1CF.
- **Fonts:** Hind for all text (it also covers Devanagari); Barlow Condensed for figures, dates
  and the postmark (tabular numbers). Headings are large and light, not bold.
- **Icons:** outline line icons (Lucide), one stroke width.
- **Shapes:** 12px rounded cards and buttons, 8px chips. No pill-shaped chips.
- **Voice:** calm, short and plain. One idea per sentence. No hype.

## Tech and design system

- **Stack:** Next.js (App Router) + **HeroUI v3** (`@heroui/react`, `@heroui/styles`) + Tailwind CSS v4.
  Static pages are fine; no backend needed. HeroUI v3 is themed with CSS tokens, not the old v2
  `heroui()` Tailwind plugin.
- **Use HeroUI components:** Button, Card, Chip, Accordion (FAQ), Separator, Link.
- **Theme (in `app/globals.css`, after the imports)**, matching the Android app:

```css
@import "tailwindcss";
@import "@heroui/styles";

@layer theme {
  :root {
    --accent-foreground: var(--background);
    --radius: 4px;          /* buttons (3xl) = 12px, cards = 12px */
    --field-radius: 12px;
    --font-sans: var(--font-hind), system-ui, sans-serif;
    --surface-shadow: 0 0 0 0 transparent;
  }
  :root, .light, [data-theme="light"] {
    --accent: #1E2B5C;
    --danger: #C8102E;
    --background: #F3F6F9;
    --foreground: #172347;
    --surface: #FCFDFE;
    --muted: #4A5888;
    --border: #D5DFEA;
  }
  .dark, [data-theme="dark"] {
    --accent: #C9D8F0;
    --danger: #FF8A8F;
    --background: #0C1424;
    --foreground: #E6ECF5;
    --surface: #111B2E;
    --muted: #A3B1CF;
    --border: #223150;
  }
}
```

  - Cards have no shadow in either theme; give them a 1px `border-border` hairline instead.
  - `<body className="bg-background text-foreground">`; switch theme with `class="dark"` on `<html>`.
- **Buttons:** `variant="primary"` for the main call to action, `variant="secondary"` for the rest.
- **Fonts:** Hind (400/500/600) for text and Barlow Condensed (500/600) for figures and dates
  (`next/font/google`). Use `font-variant-numeric: tabular-nums` on dates and times.
- **Layout:** minimal, generous white space, max content width about 1100px, light and dark
  mode following the visitor's system setting.

## Placeholders to fill in

[Play Store link] · [support email] · [owner or company name] · [country / jurisdiction] ·
[pricing] · [ads / data-selling statement] · [minimum age] · [website domain]
