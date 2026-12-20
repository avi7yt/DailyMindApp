import { prisma } from '../config/database.js';
import type { Prisma } from '../generated/prisma/client.js';

interface RecordAuditInput {
  userId?: string | null;
  action: string;
  resource?: string;
  ipAddress?: string;
  userAgent?: string;
  metadata?: Prisma.InputJsonValue;
}

export async function recordAuditLog(input: RecordAuditInput): Promise<void> {
  try {
    await prisma.auditLog.create({
      data: {
        userId: input.userId ?? null,
        action: input.action,
        resource: input.resource,
        ipAddress: input.ipAddress,
        userAgent: input.userAgent?.slice(0, 200),
        metadata: input.metadata,
      },
    });
  } catch {
    // Audit logging failures should never crash user requests, though primary ops remain logged
  }
}
