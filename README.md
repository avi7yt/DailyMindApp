# AI Personal Information Assistant

> *"Your Information. Your Intelligence. Your Control."*

A privacy-conscious, offline-first **Personal Information Assistant** built **Native Android first** (Kotlin + Jetpack Compose + Material 3) with a **client-agnostic REST backend** (Node.js + Express + TypeScript + PostgreSQL + Prisma) designed to support a future React + Tauri desktop client.

## Architecture Overview

```text
ai.remainder/
├── android/          # Native Android app (Kotlin, Jetpack Compose, Material 3, Hilt, Room)
├── backend/          # Client-agnostic REST API (Node.js, Express, TypeScript, Prisma, Zod)
├── docs/             # Architecture, API contracts, database schema, security threat model
├── docker-compose.yml
└── README.md
```

## Development Phases

- **Phase 1:** Project Foundation (current)
- **Phase 2:** Android UI Foundation (Splash, Onboarding, Auth UI, Adaptive Nav, Dashboard UI, Theme)
- **Phase 3:** Core Product (Calendar, Tasks, Manual Reminders, Room + Backend Sync)
- **Phase 4:** Notification System (Channels, Permissions, Scheduling, Snooze, History)
- **Phase 5:** AI Features (Inbox, PDF/Text Extraction, Approval Workflow, Assistant)
- **Phase 6:** Privacy & Security (Privacy Center, Consent, Export, Deletion, Hardening)
- **Phase 7:** Offline Sync & Testing
- **Phase 8:** Android Release Preparation
- **Phase 9:** Future Desktop Client (React + Tauri — deferred)

## Prerequisites (Verified on This Machine)

- **Android Studio** (`/Applications/Android Studio.app`, JBR OpenJDK 21)
- **Android SDK** (`~/Library/Android/sdk`, Platform `android-36.1`, Build-Tools `36.1.0` / `37.0.0`)
- **Node.js** `v24.11.0` & **npm** `11.6.1`
- **PostgreSQL 15** (via Docker Desktop or Homebrew `postgresql@15`)
