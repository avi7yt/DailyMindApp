-- When the user finished Gmail forwarding setup (or their first email arrived).
ALTER TABLE "EmailForwardAddress" ADD COLUMN "confirmedAt" TIMESTAMP(3);
