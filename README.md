# Yan AI Learning Coach

Java 21 + Spring Boot 4.2 + Spring AI 2.1 learning project. The backend currently provides a synchronous chat API, Spring AI Session storage options, and an optional PostgreSQL/pgvector RAG profile.

## Run locally

1. Copy `.env.example` to `.env` and set local database and embedding values as needed. `.env` is ignored by Git.
2. Configure the OpenAI-compatible Chat model in the local-only `src/main/resources/application-local.yml`. This file is ignored by Git; never commit API keys.
3. The default profiles are `local,session-postgres`. Start PostgreSQL with `docker compose up -d postgres`, then run:

   ```bash
   ./mvnw spring-boot:run
   ```

   To use H2 or file-based Session storage instead:

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,session-h2
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,session-file
   ```

The server listens on port `8123`. The health endpoint is `GET /api/health`; the chat endpoint is `POST /api/v1/chat`. The `session-postgres` profile enables pgvector-backed RAG and PostgreSQL Session storage, `session-h2` uses H2 for Session storage, and `session-file` stores Session data under `data/sessions`.

## Verify

```bash
./mvnw verify
```

Some integration tests call the configured model or require PostgreSQL; configure the corresponding local profile before running those tests.
