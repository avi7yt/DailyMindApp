import { z } from 'zod';
import { ClientPlatform } from '../../generated/prisma/enums.js';

export const googleAuthSchema = z.object({
  idToken: z.string().min(10, 'Google ID token is required'),
  platform: z.enum([ClientPlatform.ANDROID, ClientPlatform.DESKTOP, ClientPlatform.WEB]).default(ClientPlatform.ANDROID),
  deviceName: z.string().max(120).optional(),
  deviceIdentifier: z.string().max(120).optional(),
});

export const devAuthSchema = z.object({
  email: z.email('Valid email is required'),
  fullName: z.string().min(2).max(100),
  platform: z.enum([ClientPlatform.ANDROID, ClientPlatform.DESKTOP, ClientPlatform.WEB]).default(ClientPlatform.ANDROID),
  deviceName: z.string().max(120).optional(),
});

export const refreshTokenSchema = z.object({
  refreshToken: z.string().min(20, 'Refresh token is required'),
});
