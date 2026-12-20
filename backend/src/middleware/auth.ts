import type { NextFunction, Request, Response } from 'express';
import { prisma } from '../config/database.js';
import { Errors } from '../utils/appError.js';
import { verifyAccessToken } from '../utils/jwt.js';

export interface AuthContext {
  userId: string;
  sessionId: string;
  email: string;
}

declare global {
  namespace Express {
    interface Request {
      auth?: AuthContext;
    }
  }
}

export async function requireAuth(
  req: Request,
  _res: Response,
  next: NextFunction
): Promise<void> {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    next(Errors.unauthorized('Missing or invalid Authorization header'));
    return;
  }

  const token = authHeader.slice('Bearer '.length).trim();
  if (!token) {
    next(Errors.unauthorized('Missing bearer token'));
    return;
  }

  try {
    const payload = verifyAccessToken(token);
    const session = await prisma.deviceSession.findUnique({
      where: { id: payload.sid },
      select: {
        id: true,
        userId: true,
        revokedAt: true,
        expiresAt: true,
        user: {
          select: {
            isActive: true,
            email: true,
          },
        },
      },
    });

    if (
      !session ||
      session.userId !== payload.sub ||
      session.revokedAt !== null ||
      session.expiresAt <= new Date() ||
      !session.user.isActive
    ) {
      next(Errors.unauthorized('Session is invalid or has expired'));
      return;
    }

    req.auth = {
      userId: session.userId,
      sessionId: session.id,
      email: session.user.email,
    };
    next();
  } catch {
    next(Errors.unauthorized('Invalid or expired access token'));
  }
}
