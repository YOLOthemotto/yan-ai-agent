# Yan AI Learning Coach

Java 21 + Spring Boot 4.2 + Spring AI 2.1 learning project. The backend provides synchronous and streaming chat APIs, Spring AI Session storage options, and an optional PostgreSQL/pgvector RAG profile.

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

## Chat

Both `POST /api/v1/chat` (JSON) and `POST /api/v1/chat/stream` (SSE) accept a single `message` of up to 4,000 characters. Neither endpoint stores chat history. Controllers depend on `service.<feature>.*Service` interfaces. Their `@Service` implementations live under `service.<feature>.impl`.

To see individual events, run the following with a configured model (uses model quota).

```bash
curl -N http://localhost:8123/api/v1/chat/stream \
  -H 'Content-Type: application/json' \
  -H 'Accept: text/event-stream, application/problem+json' \
  -d '{"message":"用一个例子解释 Java 接口。"}'
```

The stream sends `message_start`, then `message_delta` chunks, then either `message_completed` or `message_error`. A validation error returns HTTP 400 with `ProblemDetail` before streaming starts. `app.chat.stream-idle-timeout` defaults to `60s` for the first and each subsequent text chunk. `ChatController.stream()` returns a per-request Spring MVC `SseEmitter`. `ChatSseWriter` subscribes to `Flux<String>` from the service, writes each event and cancels the subscription when MVC detects a disconnect or a write fails.

## Verify

```bash
./mvnw verify
```

Some integration tests call the configured model or require PostgreSQL; configure the corresponding local profile before running those tests.
