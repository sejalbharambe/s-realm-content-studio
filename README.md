# S-Realm Content Studio

S-Realm Content Studio is a personal content-production workspace for building and scheduling short-form and long-form video content from a library of clips and stories.

This milestone creates only the project foundation. It does not implement uploads, AI generation, TTS, FFmpeg processing, scheduling, YouTube integration, or database entities yet.

## Current Architecture

- `frontend/` - Next.js + TypeScript + Tailwind CSS + Ant Design
- `backend/` - Spring Boot + Maven
- `frontend` and `backend` run independently
- PostgreSQL settings are prepared through environment variables for later use

## What Exists In This Milestone

- Minimal frontend home page
- Minimal backend health endpoint at `GET /api/health`
- Initial folder structure for future modular growth
- Root and project-level `.gitignore` files

## Required Dependencies

Installed on this machine:

- Node.js `v22.20.0`
- npm `10.9.3`

Not installed on this machine:

- Java
- Maven
- PostgreSQL client
- FFmpeg

## Environment Variables

Frontend:

- `NEXT_PUBLIC_API_BASE_URL` - backend base URL for future frontend API calls

Backend:

- `SERVER_PORT` - backend port, default `8080`
- `SPRING_DATASOURCE_URL` - PostgreSQL JDBC URL for later database work
- `SPRING_DATASOURCE_USERNAME` - PostgreSQL username
- `SPRING_DATASOURCE_PASSWORD` - PostgreSQL password
- `SPRING_DATASOURCE_DRIVER_CLASS_NAME` - JDBC driver class, default `org.postgresql.Driver`

## How To Start The Frontend

```bash
cd frontend
npm install
npm run dev
```

The frontend runs on `http://localhost:3000` by default.

## How To Start The Backend

```bash
cd backend
mvn spring-boot:run
```

The backend runs on `http://localhost:8080` by default.

Health endpoint:

- `GET http://localhost:8080/api/health`

## Current Milestone

Foundation only.

This milestone intentionally stops at:

- project setup
- directory structure
- basic frontend shell
- basic backend shell
- health check endpoint

## Future Milestones

- Video library management
- Story management
- TTS provider integration
- Voice profiles
- Automatic clip selection
- Timeline generation
- FFmpeg rendering
- Subtitle generation and styling
- Background music
- Outro insertion
- Metadata generation
- Review workflow
- YouTube scheduling
- Later social platforms and analytics

