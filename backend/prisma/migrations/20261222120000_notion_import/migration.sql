-- AlterTable
ALTER TABLE "Task" ADD COLUMN     "notionEditedAt" TIMESTAMP(3),
ADD COLUMN     "notionPageId" TEXT;

-- CreateTable
CREATE TABLE "NotionLink" (
    "id" TEXT NOT NULL,
    "userId" TEXT NOT NULL,
    "workspaceName" TEXT,
    "encryptedAccessToken" TEXT NOT NULL,
    "encryptedRefreshToken" TEXT,
    "databaseId" TEXT,
    "databaseTitle" TEXT,
    "lastSyncedAt" TIMESTAMP(3),
    "lastError" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "NotionLink_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "NotionLink_userId_key" ON "NotionLink"("userId");

-- CreateIndex
CREATE UNIQUE INDEX "Task_userId_notionPageId_key" ON "Task"("userId", "notionPageId");

-- AddForeignKey
ALTER TABLE "NotionLink" ADD CONSTRAINT "NotionLink_userId_fkey" FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
