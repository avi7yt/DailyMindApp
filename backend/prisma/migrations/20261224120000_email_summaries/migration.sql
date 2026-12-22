-- AlterTable
ALTER TABLE "InboxItem" ADD COLUMN     "externalUrl" TEXT,
ADD COLUMN     "sender" TEXT,
ADD COLUMN     "summary" TEXT;


-- Email is now read with stricter rules (summary cards; reminders only for real dates).
-- Re-read recent mail under those rules: remove Gmail Inbox entries the user hasn't added
-- anything from, and forget which emails were already read. Tasks and events the user already
-- added from email are kept, and so are their Inbox entries.
DELETE FROM "GmailSeenMessage" AS s
WHERE s."inboxItemId" IS NULL
   OR NOT EXISTS (
     SELECT 1 FROM "AIExtraction" AS e
     WHERE e."inboxItemId" = s."inboxItemId" AND e."reviewStatus" = 'APPROVED'
   );

DELETE FROM "InboxItem" AS i
WHERE i."sourceType" = 'GMAIL'
  AND NOT EXISTS (
    SELECT 1 FROM "AIExtraction" AS e
    WHERE e."inboxItemId" = i."id" AND e."reviewStatus" = 'APPROVED'
  );
