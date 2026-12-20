import { Router } from 'express';
import { prisma } from '../../config/database.js';
import { requireAuth } from '../../middleware/auth.js';
import { validateRequest } from '../../middleware/validate.js';
import { sendSuccess } from '../../utils/apiResponse.js';
import { Errors } from '../../utils/appError.js';
import { updateProfileSchema } from './users.schema.js';

export const usersRouter = Router();

usersRouter.use(requireAuth);

usersRouter.get('/me', async (req, res) => {
  const user = await prisma.user.findUnique({
    where: { id: req.auth!.userId },
    select: {
      id: true,
      email: true,
      authProvider: true,
      createdAt: true,
      profile: true,
      preferences: true,
    },
  });

  if (!user) {
    throw Errors.notFound('User');
  }

  sendSuccess(res, user);
});

usersRouter.patch(
  '/me',
  validateRequest({ body: updateProfileSchema }),
  async (req, res) => {
    const userId = req.auth!.userId;
    const { fullName, roleTag, institution, courseOrTitle, timezone, preferences } = req.body;

    const updated = await prisma.$transaction(async (tx) => {
      if (
        fullName !== undefined ||
        roleTag !== undefined ||
        institution !== undefined ||
        courseOrTitle !== undefined ||
        timezone !== undefined
      ) {
        await tx.userProfile.upsert({
          where: { userId },
          update: {
            ...(fullName !== undefined ? { fullName: fullName.trim() } : {}),
            ...(roleTag !== undefined ? { roleTag } : {}),
            ...(institution !== undefined ? { institution } : {}),
            ...(courseOrTitle !== undefined ? { courseOrTitle } : {}),
            ...(timezone !== undefined ? { timezone } : {}),
          },
          create: {
            userId,
            fullName: fullName?.trim() || 'DailyMind User',
            roleTag: roleTag ?? 'college_student',
            institution: institution ?? null,
            courseOrTitle: courseOrTitle ?? null,
            timezone: timezone ?? 'Asia/Kolkata',
          },
        });
      }

      if (preferences) {
        await tx.userPreference.upsert({
          where: { userId },
          update: {
            ...(preferences.theme !== undefined ? { theme: preferences.theme } : {}),
            ...(preferences.defaultReminderMinutes !== undefined
              ? { defaultReminderMinutes: preferences.defaultReminderMinutes }
              : {}),
            ...(preferences.hideSensitiveLockScreen !== undefined
              ? { hideSensitiveLockScreen: preferences.hideSensitiveLockScreen }
              : {}),
            ...(preferences.dailyBriefingEnabled !== undefined
              ? { dailyBriefingEnabled: preferences.dailyBriefingEnabled }
              : {}),
            ...(preferences.dailyBriefingTime !== undefined
              ? { dailyBriefingTime: preferences.dailyBriefingTime }
              : {}),
          },
          create: { userId },
        });
      }

      return tx.user.findUniqueOrThrow({
        where: { id: userId },
        select: {
          id: true,
          email: true,
          authProvider: true,
          createdAt: true,
          profile: true,
          preferences: true,
        },
      });
    });

    sendSuccess(res, updated);
  }
);

/**
 * Permanently deletes the signed-in account. Every user-owned table cascades on the user row
 * (profile, preferences, sessions, tasks, events, reminders, inbox, AI data); audit logs keep
 * their rows with userId set to null.
 */
usersRouter.delete('/me', async (req, res) => {
  const userId = req.auth!.userId;
  const { count } = await prisma.user.deleteMany({ where: { id: userId } });
  if (count === 0) {
    throw Errors.notFound('User');
  }
  sendSuccess(res, { deleted: true });
});
