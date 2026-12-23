-- AlterEnum
ALTER TYPE "InboxSourceType" ADD VALUE 'EMAIL_FORWARD';

-- CreateTable
CREATE TABLE "EmailForwardAddress" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "token" TEXT NOT NULL,
    "confirmationCode" TEXT,
    "confirmationReceivedAt" TIMESTAMP(3),
    "lastReceivedAt" TIMESTAMP(3),
    "dailyCount" INTEGER NOT NULL DEFAULT 0,
    "dailyCountDate" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "EmailForwardAddress_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "EmailForwardSeen" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "messageKey" TEXT NOT NULL,
    "seenAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "EmailForwardSeen_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "EmailForwardAddress_userId_key" ON "EmailForwardAddress"("userId");

-- CreateIndex
CREATE UNIQUE INDEX "EmailForwardAddress_token_key" ON "EmailForwardAddress"("token");

-- CreateIndex
CREATE INDEX "EmailForwardSeen_userId_seenAt_idx" ON "EmailForwardSeen"("userId", "seenAt");

-- CreateIndex
CREATE UNIQUE INDEX "EmailForwardSeen_userId_messageKey_key" ON "EmailForwardSeen"("userId", "messageKey");

-- AddForeignKey
ALTER TABLE "EmailForwardAddress" ADD CONSTRAINT "EmailForwardAddress_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "EmailForwardSeen" ADD CONSTRAINT "EmailForwardSeen_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
