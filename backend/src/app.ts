import cors from 'cors';
import express from 'express';
import { rateLimit } from 'express-rate-limit';
import helmet from 'helmet';
import { pinoHttp } from 'pino-http';
import swaggerUi from 'swagger-ui-express';
import { checkDatabaseHealth } from './config/database.js';
import { env } from './config/env.js';
import { logger } from './config/logger.js';
import { openApiSpec } from './config/openapi.js';
import { errorHandler, notFoundHandler } from './middleware/errorHandler.js';
import { assistantRouter } from './modules/assistant/assistant.routes.js';
import { authRouter } from './modules/auth/auth.routes.js';
import { eventsRouter } from './modules/events/events.routes.js';
import { inboxRouter } from './modules/inbox/inbox.routes.js';
import { inboundRouter } from './modules/inbound/inbound.routes.js';
import { integrationsRouter, notionCallbackHandler } from './modules/integrations/integrations.routes.js';
import { remindersRouter } from './modules/reminders/reminders.routes.js';
import { tasksRouter } from './modules/tasks/tasks.routes.js';
import { usersRouter } from './modules/users/users.routes.js';
import { sendSuccess } from './utils/apiResponse.js';

export function createApp() {
  const app = express();

  app.set('trust proxy', 1);

  app.use(helmet());
  app.use(
    cors({
      origin: env.CORS_ORIGIN === '*' ? true : env.CORS_ORIGIN.split(','),
      credentials: true,
    })
  );
  // Forwarded email from the Cloudflare worker: signed, read as raw bytes, and outside the
  // per-IP rate limit (all worker traffic shares a few IPs). Must come before express.json.
  app.use(`${env.API_PREFIX}/inbound`, inboundRouter);
  // A photo for the assistant (base64, up to 2 MB decoded) needs a bigger body; parsed bodies skip the global parser.
  app.use(`${env.API_PREFIX}/assistant/ask`, express.json({ limit: '4mb' }));
  app.use(express.json({ limit: '1mb' }));
  app.use(express.urlencoded({ extended: true, limit: '1mb' }));

  if (env.NODE_ENV !== 'test') {
    app.use(
      pinoHttp({
        logger,
      })
    );
  }

  app.use(
    rateLimit({
      windowMs: 15 * 60 * 1000,
      max: 200,
      standardHeaders: true,
      legacyHeaders: false,
      message: {
        success: false,
        error: {
          code: 'RATE_LIMIT_EXCEEDED',
          message: 'Too many requests, please try again later.',
        },
      },
    })
  );

  const apiRouter = express.Router();

  apiRouter.get('/health', async (_req, res) => {
    const dbHealthy = await checkDatabaseHealth();
    const statusCode = dbHealthy ? 200 : 503;

    res.status(statusCode).json({
      success: dbHealthy,
      data: {
        service: 'dailymind-backend',
        status: dbHealthy ? 'healthy' : 'degraded',
        database: dbHealthy ? 'connected' : 'unreachable',
        defaultTimezone: env.DEFAULT_TIMEZONE,
        timestamp: new Date().toISOString(),
      },
    });
  });

  apiRouter.use('/auth', authRouter);
  apiRouter.use('/users', usersRouter);
  apiRouter.use('/tasks', tasksRouter);
  apiRouter.use('/events', eventsRouter);
  apiRouter.use('/reminders', remindersRouter);
  apiRouter.use('/inbox', inboxRouter);
  // Public: Notion's browser redirect lands here with no app session (checked via sealed state).
  apiRouter.get('/integrations/notion/callback', notionCallbackHandler);
  apiRouter.use('/integrations', integrationsRouter);
  apiRouter.use('/assistant', assistantRouter);

  apiRouter.use('/docs', swaggerUi.serve, swaggerUi.setup(openApiSpec));
  apiRouter.get('/openapi.json', (_req, res) => sendSuccess(res, openApiSpec));

  app.use(env.API_PREFIX, apiRouter);

  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}
