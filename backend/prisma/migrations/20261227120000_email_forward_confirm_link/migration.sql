-- Gmail now confirms forwarding with a link instead of a code.
ALTER TABLE "EmailForwardAddress" ADD COLUMN "confirmationUrl" TEXT;
