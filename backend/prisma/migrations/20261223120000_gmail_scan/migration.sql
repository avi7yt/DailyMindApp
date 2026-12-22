-- AlterEnum
ALTER TYPE "InboxSourceType" ADD VALUE 'GMAIL';

-- CreateTable
CREATE TABLE "GmailLink" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "googleEmail" TEXT,
    "encryptedRefreshToken" TEXT NOT NULL,
    "lastSyncedAt" TIMESTAMP(3),
    "lastError" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "GmailLink_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "GmailSeenMessage" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "messageId" TEXT NOT NULL,
    "inboxItemId" TEXT,
    "seenAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "GmailSeenMessage_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "GmailLink_userId_key" ON "GmailLink"("userId");

-- CreateIndex
CREATE INDEX "GmailSeenMessage_userId_seenAt_idx" ON "GmailSeenMessage"("userId", "seenAt");

-- CreateIndex
CREATE UNIQUE INDEX "GmailSeenMessage_userId_messageId_key" ON "GmailSeenMessage"("userId", "messageId");

-- AddForeignKey
ALTER TABLE "GmailLink" ADD CONSTRAINT "GmailLink_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "GmailSeenMessage" ADD CONSTRAINT "GmailSeenMessage_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
