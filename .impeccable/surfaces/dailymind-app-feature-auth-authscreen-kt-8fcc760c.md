---
version: 1
slug: "dailymind-app-feature-auth-authscreen-kt-8fcc760c"
primary_target: "android/app/src/main/java/com/dailymind/app/feature/auth/AuthScreen.kt"
related_targets: []
---

# Surface brief: Sign-in screen

Scope: android/app/src/main/java/com/dailymind/app/feature/auth/AuthScreen.kt (the screen after onboarding).
Mode: persuade (light; native Material 3).
Audience and job: a new person, any of the five roles, deciding to sign in. In 3 seconds they must understand what the app does.
Proof: none beyond product facts; the example reminder is labelled "Example".
Constraints: privacy text word for word; one Google button only; Material 3; edge-to-edge insets; light and dark; sp type.
Inherits: the app's world in .impeccable/surfaces/android.md (inland letter, postmark signature).

## Direction contract

THESIS: The sign-in screen shows the promise working instead of describing it: a reminder DailyMind fired for a deadline someone pasted. It refuses the category default of a logo, a welcome headline and a feature list.

OWN-WORLD: Letter-blue top sheet (primaryContainer) holding one white slip shaped like an Android notification; ink text; the slip's postmark in post-box red because it is due today; plain page ground below; hairline borders; Inter, Barlow Condensed only in the postmark.

STORY: The visitor sees a reminder for "Submit DBMS assignment, due 5:00 PM", reads that it came from a pasted message, reads the one-line promise, sees the privacy commitment, taps Continue with Google.

FIRST VIEWPORT: Wordmark top-left on the blue sheet; "Example" label; the reminder slip at full width with its red postmark in the right column; the pasted message above it, joined by a short hairline. Below on the page: headline, the sync sentence, privacy rows, and the full-width ink button anchored at the bottom.

FORM: "The reminder that fires", candidate 7 of 7, seed:3ef30635b2b8aa08. Signature motion: the postmark stamps onto the slip once on open (scale down and fade in), skipped when animations are off.

FINISH: "unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance"
