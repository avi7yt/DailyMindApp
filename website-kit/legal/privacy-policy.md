# Privacy Policy

**DailyMind**
Effective date: [DD Month YYYY]

DailyMind is an Android app that turns the messages, emails and notices you choose to share into tasks, events and reminders. This policy explains what information DailyMind collects, why, where it is kept, and the choices you have.

DailyMind is operated by [owner or company name] ("we", "us"). If you have any question about this policy, write to [support email].

## The short version

- DailyMind reads text you choose to paste or share into it. It reads your Gmail only if you connect Gmail, and never reads your WhatsApp, SMS or other apps.
- Text you send for AI capture, and questions you ask the Assistant, are processed by an AI service (Google Gemini) to produce suggestions and answers.
- Nothing the AI suggests is added until you approve it.
- Your profile photo stays on your phone.
- We do not show ads and we do not sell your personal information.
- You can export your data or delete your account at any time from inside the app.

## 1. Information we collect

### Account information
You sign in with your Google account. Google shares your **name, email address, Google account ID and profile picture link** with us. We use them to create and identify your account.

You can also add a **role** (for example Student or Freelancer) and a **display name**. If you choose a profile photo inside the app, it is stored only on your phone and is never uploaded.

### What you create in the app
We store the **tasks, subtasks, events, reminders, categories and preferences** you create (such as work hours, briefing time and theme), so they sync across your devices and are kept safe if you change phones.

### Text you share for AI capture
When you paste or share text into DailyMind, it goes to the **Assistant**, which suggests tasks and events from it. You confirm each one before it's added. Like other Assistant messages, this text is **not stored on our servers**. Text you pasted into the Inbox in earlier versions is kept, with the suggestions the AI made from it, until you delete it. You can switch AI off at any time with **Pause AI**.

### Assistant questions
When you ask the Assistant something, we send your question, the recent conversation, and a list of your tasks (open ones, plus those completed in the last 7 days) and events (from 7 days ago to 30 days ahead) to the AI service so it can answer. **Assistant conversations are not stored on our servers.**

### Google Calendar (only if you connect it)
If you choose to connect Google Calendar, DailyMind asks Google for permission to view and edit events in your calendars. We then store:

- an **encrypted Google access key** (a "refresh token") that lets DailyMind keep your calendar in sync;
- the **email address of the connected Google account**;
- **copies of events from your main calendar**, from about a month in the past to six months ahead.

DailyMind also writes the events you create in DailyMind into that calendar. You can disconnect at any time in **Profile → Settings → Connected apps**. Disconnecting revokes DailyMind's access and removes the copied Google events from DailyMind.

### Notion (only if you connect it)
If you choose to connect Notion, Notion asks you which pages and databases to share with DailyMind. DailyMind can read only what you share there, and it never changes anything in Notion. We store:

- an **encrypted Notion access key** and the **name of your Notion workspace**;
- **which database you chose** to import from, and its title;
- for each page in that database that has a due date: its **title, due date, status and priority**, saved as a DailyMind task with a link back to the page.

Other pages and the content inside pages are not read or stored. You can disconnect at any time in **Profile → Settings → Connected apps**. Disconnecting deletes the stored access key and removes the imported tasks from DailyMind. To remove DailyMind's access on Notion's side as well, open Notion, then **Settings → Connections**.

### Gmail (only if you connect it)
If you choose to connect Gmail, Google asks you to let DailyMind **read your email** (read-only access). DailyMind never sends, changes or deletes email. About every ten minutes while you use the app, and when you refresh Inbox, DailyMind looks at email received in your inbox in the **last 3 days**, skipping Gmail's Promotions, Social and Forums tabs, sent mail, drafts and spam. It reads up to 8 new emails at a time.

For each new email, the sender, subject, date and the first part of the message (up to about 4,000 characters) are sent to the AI service described in section 3, which decides whether the email looks important, writes a one- or two-sentence summary, and notes any date or deadline in it. Then:

- if the email looks important, we store **its sender, subject, date, that first part of the message, the summary, any dated suggestion and a link to open it in Gmail**, and show it in your Inbox until you dismiss it;
- if it doesn't, we store only **Google's ID for that email**, so it isn't read again. These IDs are deleted after 14 days.

A reminder is only created when you tap **Set reminder** or **Add to calendar** on an email.

We also store an **encrypted Google access key** and **your Gmail address**. Attachments are never read. You can disconnect at any time in **Profile → Settings → Connected apps**. Disconnecting deletes the access key, the stored email IDs and every Inbox entry made from your email; reminders and events you already set stay. You can also remove DailyMind's access in your Google Account under **Security → Third-party apps & services**.

### Device and security information
For each phone you sign in on, we store its **platform and device name** and a **sign-in session**, so you stay signed in and can be signed out remotely. We also keep a **security record** of account actions (such as signing in, connecting a calendar, Notion or Gmail, or exporting data) with the **time, IP address and device type**. This record never contains your messages or task titles.

### What we do not collect
- We do not read your messages, contacts, SMS, photos or files, or your email unless you connect Gmail.
- We do not track your location.
- The app contains no advertising, analytics or third-party tracking tools.

## 2. How we use your information

We use your information only to:

- run DailyMind: show your tasks and calendar, sync them across devices, and send your reminders and daily briefing;
- turn the text you share into suggestions, and answer your Assistant questions;
- keep your Google Calendar in sync, import tasks from Notion, and summarise your important recent email, if you connected them;
- keep your account secure and prevent misuse;
- answer you when you contact us.

We do not use your information for advertising, and we do not sell or rent it to anyone.

## 3. AI processing

DailyMind uses **Google's Gemini API** to read the text you share, to look for tasks in your recent email if you connected Gmail, and to answer Assistant questions. Only the content described in section 1 is sent, and only when you capture text, when DailyMind checks your email, or when you ask a question.

[While DailyMind is in testing, it uses the free tier of the Gemini API. Under Google's terms for that tier, Google may use content sent to it to improve its products, and people at Google may review it. Please don't paste anything you aren't comfortable being processed this way. — **Owner: keep this paragraph while you use the free tier. Remove or change it once you move to a paid plan.**]

[**Owner: if you set a Groq API key on the server as a backup AI service, add:** "If Gemini is unavailable, the same content may be processed by Groq instead."]

The AI can make mistakes. That is why nothing is added to your tasks or calendar until you approve it.

## 4. Google user data

DailyMind's use and transfer of information received from Google APIs follows the [Google API Services User Data Policy](https://developers.google.com/terms/api-services-user-data-policy), including the Limited Use requirements.

In particular, data from your Google Calendar is used only to show and sync your events inside DailyMind, and data from your Gmail is used only to show you summaries of important email and suggest reminders inside DailyMind. Email content is sent to the AI service in section 3 only to make those summaries and suggestions for you. It is not used for advertising, not sold, not used to train AI models, and not read by people, except when you ask us for help and give us permission, when it is needed for security, or when the law requires it.

## 5. Where your information is stored

- Our application server runs on **Render**, in the Singapore region.
- Our database is hosted by **Neon** (PostgreSQL on Amazon Web Services), in the Singapore region.
- Your tasks and events are also saved on your phone, so the app works offline.

These providers store and process data for us and may not use it for their own purposes. If you live outside Singapore, your information is transferred to and stored in Singapore.

## 6. Who we share it with

We share information only with the services that run DailyMind:

| Service | What it receives | Why |
|---|---|---|
| Google (Sign-In) | Your sign-in request | To confirm who you are |
| Google (Gemini API) | Text you capture; recent emails, if you connect Gmail; Assistant questions and the task and event list described above | To produce suggestions and answers |
| Google (Calendar API) | Your calendar events, only if you connect | To sync your calendar |
| Google (Gmail API) | Requests to read your recent email, only if you connect | To summarise important email and find dates in it |
| Notion | Requests to read the database you chose, only if you connect | To import your tasks |
| Render | All data passing through our server | Hosting |
| Neon / Amazon Web Services | Stored account data | Database hosting |

We may also disclose information if the law requires it, or to protect the safety of our users or the public.

## 7. How long we keep it

- We keep your account information and content for as long as you have an account.
- Inbox text and suggestions are kept until you delete them or your account.
- Copied Google Calendar events are removed when you disconnect Google Calendar, imported Notion tasks when you disconnect Notion, and Inbox entries made from email when you disconnect Gmail.
- When you delete your account, your account and everything linked to it are permanently deleted from our database: profile, tasks, events, reminders, inbox items, AI suggestions, Google Calendar, Notion and Gmail connections, and sign-in sessions.
- The security record described in section 1 is kept for security purposes after deletion, but it is no longer linked to your account. [**Owner: state a retention period here, for example 90 days, once the server deletes older records automatically.**]
- Backups made by our database provider may hold deleted data for a short time until they expire.

## 8. Your choices and rights

- **See and export your data:** Profile → Settings → Export my data saves a copy of your data as a file.
- **Correct it:** you can edit your profile, tasks and events at any time.
- **Pause AI:** turn AI capture off completely in the app.
- **Disconnect Google Calendar, Notion or Gmail:** Profile → Settings → Connected apps.
- **Notifications:** turn off reminders, the daily briefing or "New tasks found", or hide them on the lock screen, in Settings.
- **Delete your account:** see below.

Depending on where you live, you may have more rights, for example to object to processing or to complain to a data protection authority. To use any of them, write to [support email].

## 9. Deleting your account

In the app: **Profile → Settings → Delete account**, then confirm. Your account and its data are deleted from our servers straight away, as described in section 7.

If you can't open the app, email [support email] from the email address of your DailyMind account and ask us to delete it. We will do so within [30] days and confirm by email.

## 10. Security

All traffic between the app and our server is encrypted (HTTPS). Google Calendar, Gmail and Notion access keys are stored encrypted. Each account can only access its own data. No system is perfectly secure, but we work to protect your information and will tell you if a breach affects you, as required by law.

## 11. Permissions on your phone

- **Notifications:** for reminders, the daily briefing and "New tasks found".
- **Alarms & reminders (exact alarms):** so reminders arrive on time.
- **Run at startup:** so your reminders are set again after the phone restarts.
- **Internet:** to sync with your account.

DailyMind does not ask for access to your contacts, location, camera, microphone, SMS or files.

## 12. Children

DailyMind is not meant for children under [13 / 16 — owner to decide]. We do not knowingly collect information from them. If you believe a child has given us information, contact us and we will delete it.

## 13. Changes to this policy

If we change this policy, we will update the date at the top of this page. If the changes are significant, we will also tell you in the app before they take effect.

## 14. Contact

[Owner or company name]
[Postal address, if you have one]
Email: [support email]
