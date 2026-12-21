# DailyMind website kit

Everything the website needs to look and read like the app.

## Logo (`logo/`)

The mark is the app's launcher icon: a slightly turned postmark with a check, in ink `#1E2B5C`.
The SVGs use the launcher's exact geometry, and the "DailyMind" text is converted to outlines,
so no font is needed to show it.

| File | Use |
|---|---|
| `dailymind-logo.svg` / `.png` | Header logo (mark + name) on light backgrounds |
| `dailymind-logo-on-dark.svg` / `.png` | Header logo on dark backgrounds |
| `dailymind-mark.svg` | The mark alone, light backgrounds |
| `dailymind-mark-on-dark.svg` | The mark alone, dark backgrounds |
| `dailymind-app-icon.svg`, `dailymind-app-icon-512.png` | App icon with rounded corners (hero, download section) |
| `dailymind-play-icon-512.png` | Square 512 × 512 icon for the Google Play listing (Play rounds it) |
| `favicon.svg`, `favicon-32.png` | Browser tab icon |
| `apple-touch-icon.png` (180), `icon-192.png` | Home-screen / web-manifest icons |

```html
<link rel="icon" href="/favicon.svg" type="image/svg+xml">
<link rel="icon" href="/favicon-32.png" sizes="32x32" type="image/png">
<link rel="apple-touch-icon" href="/apple-touch-icon.png">
```

Rules: keep clear space around the logo at least the height of the "D". Don't recolour it
outside ink / light ink, stretch it, add shadows or gradients, or straighten the tilt.
Minimum size: 24 px tall for the full logo, 16 px for the mark.

## Theme (`theme/`)

- `theme.css`: plain CSS tokens (`--dm-*`) for light and dark, base styles, and ready classes:
  `.dm-card`, `.dm-button--primary`, `.dm-button--outline`, `.dm-postmark`. Works on any site.
- `tailwind-heroui.css`: for a Next.js + Tailwind v4 site. Adds utilities (`bg-page`,
  `text-ink`, `border-hairline`, `rounded-card`, `font-figures`…) and maps HeroUI v3 tokens.

Look in one line: white page, slate neutrals, ink as the only accent, flat cards with 1px
hairlines, Hind for text and Barlow Condensed for dates. Post-box red only means urgent or
overdue. The postmark date stamp is the signature; use it sparingly.

## Legal (`legal/`)

- `privacy-policy.md` → publish at `/privacy`
- `terms-of-service.md` → publish at `/terms`

Both are written from what the app and server actually do (checked against the code on
22 Dec 2026). Before publishing:

1. Fill every `[bracketed]` placeholder: owner or company name, support email, country and
   courts, minimum age, effective date.
2. Decide on the Gemini free-tier paragraph in the privacy policy (keep it while on the free
   tier) and the Groq line (only if a Groq key is set on Render).
3. Have someone qualified review them. These are drafts, not legal advice.
4. Put the final URLs and support email into `AppLinks` in
   `android/app/src/main/java/com/dailymind/app/feature/settings/SettingsScreen.kt`, so the app's
   Settings links work.

Google Play also wants an account-deletion URL. Section 9 of the privacy policy covers it, so
`/privacy#9-deleting-your-account`, or a short `/delete-account` page with the same text, works.
