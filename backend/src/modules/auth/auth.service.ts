import crypto from 'node:crypto';
import { OAuth2Client } from 'google-auth-library';
import { prisma } from '../../config/database.js';
import { env } from '../../config/env.js';
import { ClientPlatform } from '../../generated/prisma/enums.js';
import { recordAuditLog } from '../../services/auditService.js';
import { Errors } from '../../utils/appError.js';
import {
  hashToken,
  signAccessToken,
  signRefreshToken,
  verifyRefreshToken,
} from '../../utils/jwt.js';

const googleClient = env.GOOGLE_CLIENT_ID ? new OAuth2Client(env.GOOGLE_CLIENT_ID) : null;

interface IssueSessionInput {
  email: string;
  googleSub: string | null;
  fullName: string;
  avatarUrl?: string | null;
  platform: ClientPlatform;
  deviceName?: string;
  deviceIdentifier?: string;
  ipAddress?: string;
  userAgent?: string;
}

function computeRefreshExpiry(): Date {
  const days = 30;
  return new Date(Date.now() + days * 24 * 60 * 60 * 1000);
}

async function issueUserSession(input: IssueSessionInput) {
  const normalizedEmail = input.email.trim().toLowerCase();

  const result = await prisma.$transaction(async (tx) => {
    const existingBySub = input.googleSub
      ? await tx.user.findUnique({ where: { googleSub: input.googleSub } })
      : null;

    const existing =
      existingBySub ?? (await tx.user.findUnique({ where: { email: normalizedEmail } }));

    if (existing && !existing.isActive) {
      throw Errors.forbidden('This account has been deactivated');
    }

    const user = existing
      ? await tx.user.update({
          where: { id: existing.id },
          data: {
            email: normalizedEmail,
            ...(input.googleSub ? { googleSub: input.googleSub } : {}),
          },
        })
      : await tx.user.create({
          data: {
            email: normalizedEmail,
            googleSub: input.googleSub,
            profile: {
              create: {
                fullName: input.fullName.trim(),
                avatarUrl: input.avatarUrl ?? null,
                timezone: env.DEFAULT_TIMEZONE,
              },
            },
            preferences: {
              create: {},
            },
          },
        });

    const profile = await tx.userProfile.upsert({
      where: { userId: user.id },
      update: {
        ...(input.avatarUrl ? { avatarUrl: input.avatarUrl } : {}),
      },
      create: {
        userId: user.id,
        fullName: input.fullName.trim(),
        avatarUrl: input.avatarUrl ?? null,
        timezone: env.DEFAULT_TIMEZONE,
      },
    });

    const preferences = await tx.userPreference.upsert({
      where: { userId: user.id },
      update: {},
      create: { userId: user.id },
    });

    const sessionId = crypto.randomUUID();
    const accessToken = signAccessToken(user.id, sessionId, user.email);
    const refreshToken = signRefreshToken(user.id, sessionId);

    await tx.deviceSession.create({
      data: {
        id: sessionId,
        userId: user.id,
        platform: input.platform,
        deviceName: input.deviceName,
        deviceIdentifier: input.deviceIdentifier,
        refreshTokenHash: hashToken(refreshToken),
        expiresAt: computeRefreshExpiry(),
      },
    });

    return { user, profile, preferences, sessionId, accessToken, refreshToken };
  });

  await recordAuditLog({
    userId: result.user.id,
    action: 'AUTH_LOGIN',
    resource: `session:${result.sessionId}`,
    ipAddress: input.ipAddress,
    userAgent: input.userAgent,
    metadata: { platform: input.platform },
  });

  return {
    accessToken: result.accessToken,
    refreshToken: result.refreshToken,
    tokenType: 'Bearer',
    expiresIn: env.JWT_ACCESS_EXPIRES_IN,
    user: {
      id: result.user.id,
      email: result.user.email,
      profile: result.profile,
      preferences: result.preferences,
    },
  };
}

export async function authenticateWithGoogle(params: {
  idToken: string;
  platform: ClientPlatform;
  deviceName?: string;
  deviceIdentifier?: string;
  ipAddress?: string;
  userAgent?: string;
}) {
  if (!googleClient || !env.GOOGLE_CLIENT_ID) {
    throw Errors.badRequest(
      'Google OAuth is not configured on this server (missing GOOGLE_CLIENT_ID)'
    );
  }

  let payload;
  try {
    const ticket = await googleClient.verifyIdToken({
      idToken: params.idToken,
      audience: env.GOOGLE_CLIENT_ID,
    });
    payload = ticket.getPayload();
  } catch {
    throw Errors.unauthorized('Invalid Google ID token');
  }

  if (!payload || !payload.email || !payload.email_verified) {
    throw Errors.unauthorized('Verified Google email is required');
  }

  return issueUserSession({
    email: payload.email,
    googleSub: payload.sub,
    fullName: payload.name ?? payload.email.split('@')[0] ?? 'DailyMind User',
    avatarUrl: payload.picture ?? null,
    platform: params.platform,
    deviceName: params.deviceName,
    deviceIdentifier: params.deviceIdentifier,
    ipAddress: params.ipAddress,
    userAgent: params.userAgent,
  });
}

export async function authenticateDevSession(params: {
  email: string;
  fullName: string;
  platform: ClientPlatform;
  deviceName?: string;
  ipAddress?: string;
  userAgent?: string;
}) {
  if (env.NODE_ENV === 'production' || env.GOOGLE_CLIENT_ID) {
    throw Errors.forbidden(
      'Development sign-in is disabled when production mode or GOOGLE_CLIENT_ID is active'
    );
  }

  return issueUserSession({
    email: params.email,
    googleSub: null,
    fullName: params.fullName,
    platform: params.platform,
    deviceName: params.deviceName,
    ipAddress: params.ipAddress,
    userAgent: params.userAgent,
  });
}

export async function rotateRefreshToken(params: {
  refreshToken: string;
  ipAddress?: string;
  userAgent?: string;
}) {
  let decoded;
  try {
    decoded = verifyRefreshToken(params.refreshToken);
  } catch {
    throw Errors.unauthorized('Invalid or expired refresh token');
  }

  const session = await prisma.deviceSession.findUnique({
    where: { id: decoded.sid },
    include: { user: true },
  });

  if (
    !session ||
    session.userId !== decoded.sub ||
    session.revokedAt !== null ||
    session.expiresAt <= new Date() ||
    !session.user.isActive
  ) {
    throw Errors.unauthorized('Refresh session is no longer valid');
  }

  const presentedHash = hashToken(params.refreshToken);
  if (session.refreshTokenHash !== presentedHash) {
    // Possible token reuse: revoke the session immediately
    await prisma.deviceSession.update({
      where: { id: session.id },
      data: { revokedAt: new Date() },
    });
    await recordAuditLog({
      userId: session.userId,
      action: 'AUTH_REFRESH_REUSE_DETECTED',
      resource: `session:${session.id}`,
      ipAddress: params.ipAddress,
      userAgent: params.userAgent,
    });
    throw Errors.unauthorized('Refresh token mismatch; session revoked');
  }

  const newAccessToken = signAccessToken(session.userId, session.id, session.user.email);
  const newRefreshToken = signRefreshToken(session.userId, session.id);

  await prisma.deviceSession.update({
    where: { id: session.id },
    data: {
      refreshTokenHash: hashToken(newRefreshToken),
      lastActiveAt: new Date(),
      expiresAt: computeRefreshExpiry(),
    },
  });

  return {
    accessToken: newAccessToken,
    refreshToken: newRefreshToken,
    tokenType: 'Bearer',
    expiresIn: env.JWT_ACCESS_EXPIRES_IN,
  };
}

export async function revokeSession(params: {
  userId: string;
  sessionId: string;
  ipAddress?: string;
  userAgent?: string;
}) {
  await prisma.deviceSession.updateMany({
    where: {
      id: params.sessionId,
      userId: params.userId,
      revokedAt: null,
    },
    data: { revokedAt: new Date() },
  });

  await recordAuditLog({
    userId: params.userId,
    action: 'AUTH_LOGOUT',
    resource: `session:${params.sessionId}`,
    ipAddress: params.ipAddress,
    userAgent: params.userAgent,
  });
}
