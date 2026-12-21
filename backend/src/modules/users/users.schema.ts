import { z } from 'zod';
import { ThemePreference } from '../../generated/prisma/enums.js';
import { isValidTimeZone } from '../../utils/timezone.js';

export const updateProfileSchema = z.object({
  fullName: z.string().min(2).max(100).optional(),
  roleTag: z.string().min(2).max(40).optional(),
  institution: z.string().max(160).nullable().optional(),
  courseOrTitle: z.string().max(160).nullable().optional(),
  timezone: z.string().min(3).max(64).refine(isValidTimeZone, 'Unknown timezone').optional(),
  preferences: z
    .object({
      theme: z
        .enum([ThemePreference.SYSTEM, ThemePreference.LIGHT, ThemePreference.DARK])
        .optional(),
      defaultReminderMinutes: z.number().int().min(0).max(10080).optional(),
      hideSensitiveLockScreen: z.boolean().optional(),
      dailyBriefingEnabled: z.boolean().optional(),
      dailyBriefingTime: z
        .string()
        .regex(/^\d{2}:\d{2}$/, 'Use HH:MM 24-hour format')
        .optional(),
    })
    .optional(),
});
