export const openApiSpec = {
  openapi: '3.0.3',
  info: {
    title: 'DailyMind API',
    version: '1.0.0',
    description:
      'Client-agnostic REST API for the DailyMind Personal Work Intelligence Platform (Native Android & future React/Tauri Desktop).',
  },
  servers: [
    {
      url: '/api/v1',
      description: 'Version 1 API',
    },
  ],
  components: {
    securitySchemes: {
      bearerAuth: {
        type: 'http',
        scheme: 'bearer',
        bearerFormat: 'JWT',
      },
    },
  },
  tags: [
    { name: 'Health', description: 'Service & database readiness checks' },
    { name: 'Auth', description: 'Google OAuth, JWT session rotation, and logout' },
    { name: 'Users', description: 'Authenticated user profile and preferences' },
    { name: 'Tasks', description: 'Task manager & subtasks CRUD' },
    { name: 'Events', description: 'Personal calendar events & categories' },
    { name: 'Reminders', description: 'Manual reminders linked to tasks or events' },
  ],
  paths: {
    '/health': {
      get: {
        tags: ['Health'],
        summary: 'API & Database Health Check',
        responses: {
          '200': { description: 'Service is healthy' },
          '503': { description: 'Service degraded (database unreachable)' },
        },
      },
    },
    '/auth/google': {
      post: {
        tags: ['Auth'],
        summary: 'Authenticate with Google ID Token',
        responses: { '200': { description: 'JWT access + refresh tokens issued' } },
      },
    },
    '/auth/dev-session': {
      post: {
        tags: ['Auth'],
        summary: 'Local development session (disabled in production or when GOOGLE_CLIENT_ID is set)',
        responses: { '200': { description: 'JWT access + refresh tokens issued' } },
      },
    },
    '/auth/refresh': {
      post: {
        tags: ['Auth'],
        summary: 'Rotate refresh token and issue a fresh access token',
        responses: { '200': { description: 'Tokens rotated' } },
      },
    },
    '/auth/logout': {
      post: {
        tags: ['Auth'],
        security: [{ bearerAuth: [] }],
        summary: 'Revoke current device session',
        responses: { '200': { description: 'Session revoked' } },
      },
    },
    '/users/me': {
      get: {
        tags: ['Users'],
        security: [{ bearerAuth: [] }],
        summary: 'Get authenticated profile and preferences',
        responses: { '200': { description: 'User profile & preferences' } },
      },
      patch: {
        tags: ['Users'],
        security: [{ bearerAuth: [] }],
        summary: 'Update authenticated profile and preferences',
        responses: { '200': { description: 'Updated user profile & preferences' } },
      },
    },
    '/tasks': {
      get: {
        tags: ['Tasks'],
        security: [{ bearerAuth: [] }],
        summary: 'List tasks for authenticated user',
        responses: { '200': { description: 'List of tasks with subtasks & reminders' } },
      },
      post: {
        tags: ['Tasks'],
        security: [{ bearerAuth: [] }],
        summary: 'Create a task (supports client-generated UUID, subtasks, and reminders)',
        responses: { '201': { description: 'Task created' } },
      },
    },
    '/tasks/{id}': {
      get: {
        tags: ['Tasks'],
        security: [{ bearerAuth: [] }],
        summary: 'Get a single task by ID',
        responses: { '200': { description: 'Task details' } },
      },
      patch: {
        tags: ['Tasks'],
        security: [{ bearerAuth: [] }],
        summary: 'Update a task by ID',
        responses: { '200': { description: 'Updated task' } },
      },
      delete: {
        tags: ['Tasks'],
        security: [{ bearerAuth: [] }],
        summary: 'Soft-delete a task and its subtasks/reminders',
        responses: { '200': { description: 'Task deleted' } },
      },
    },
    '/events': {
      get: {
        tags: ['Events'],
        security: [{ bearerAuth: [] }],
        summary: 'List calendar events for authenticated user',
        responses: { '200': { description: 'List of calendar events' } },
      },
      post: {
        tags: ['Events'],
        security: [{ bearerAuth: [] }],
        summary: 'Create a calendar event (supports client-generated UUID and reminders)',
        responses: { '201': { description: 'Event created' } },
      },
    },
    '/events/categories': {
      get: {
        tags: ['Events'],
        security: [{ bearerAuth: [] }],
        summary: 'List event categories',
        responses: { '200': { description: 'Event categories' } },
      },
      post: {
        tags: ['Events'],
        security: [{ bearerAuth: [] }],
        summary: 'Create or restore an event category',
        responses: { '201': { description: 'Category saved' } },
      },
    },
    '/reminders': {
      get: {
        tags: ['Reminders'],
        security: [{ bearerAuth: [] }],
        summary: 'List reminders for authenticated user',
        responses: { '200': { description: 'List of reminders' } },
      },
      post: {
        tags: ['Reminders'],
        security: [{ bearerAuth: [] }],
        summary: 'Create a manual reminder attached to a user-owned task or event',
        responses: { '201': { description: 'Reminder created' } },
      },
    },
  },
};
