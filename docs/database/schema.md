# DailyMind PostgreSQL Database Design

## Core Principles

1. **Strict User Ownership:** Every domain table carries a `userId` foreign key referencing `User(id)`. All queries filter by the authenticated `req.user.id`.
2. **Client-Agnostic Schema:** Designed for Native Android today and React + Tauri desktop later without client-specific columns in core domain entities.
3. **Offline-First Sync Support:** Core syncable models (`Task`, `Subtask`, `Event`, `EventCategory`, `Reminder`) include `syncVersion`, `updatedAt`, and soft-delete `deletedAt` so Room DB and future clients can reconcile offline edits without duplicating records.
4. **Cascade vs. SetNull Deletion:**
   - Deleting a `User` cascades to all personal data (`Tasks`, `Events`, `InboxItems`, `UploadedDocuments`, `AIExtractions`, `AIConversations`, `DeviceSessions`, `UserPreference`, `UserProfile`).
   - `AuditLog.userId` uses `SetNull` so security audit trails remain intact without retaining private personal content.
   - `Task.sourceInboxId` / `Event.sourceInboxId` use `SetNull` so approved tasks/events survive if a user cleans up their inbox history.

## Entity Groups (16 Tables)

- **Identity & Sessions:** `User`, `UserProfile`, `UserPreference`, `DeviceSession`
- **Productivity Core:** `Task`, `Subtask`, `Event`, `EventCategory`, `Reminder`, `Notification`
- **AI Information Inbox & Extraction:** `InboxItem`, `UploadedDocument`, `AIExtraction`
- **Conversational Assistant:** `AIConversation`, `AIConversationMessage`
- **Security & Compliance:** `AuditLog`
