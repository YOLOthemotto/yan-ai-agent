# 阶段二：SSE 流式输出与 `SseEmitter` 学习笔记

本文对应项目当前实现，重点解释 `ChatController#stream` 如何把 Spring AI 的流式回答转换成 HTTP SSE 事件。它是阶段二的学习材料，不代表继续开发后续阶段。

## 1. 先建立整体概念

### SSE 是什么

SSE（Server-Sent Events）是一种建立在 HTTP 上的单向事件流：服务端在一个尚未结束的 HTTP 响应中，持续向客户端发送文本事件。连接方向是服务端到客户端；客户端仍通过另一个 HTTP 请求发送问题。

它适合模型逐段生成回答、进度通知、日志 tail 等“服务端持续推送文本事件”的场景。若客户端和服务端都需要在同一连接上频繁双向通信，通常应考虑 WebSocket。

和普通 JSON 请求的区别：

```text
普通请求：请求 JSON ──> 服务端处理 ──> 一个完整 JSON 响应 ──> 连接结束
SSE 请求：请求 JSON ──> 服务端持续发送事件 ──> 发送终止事件 ──> 连接结束
```

SSE 不是“模型每生成一个字符就必定发一个 HTTP 包”。模型片段、SSE 事件、TCP 包和浏览器读取到的网络 Chunk 是不同层次的边界，彼此不保证一一对应。

### `Flux<String>` 与 `SseEmitter` 的职责

本项目是 Spring MVC 应用，使用的是 Servlet MVC 运行方式：

- `Flux<String>` 是 Service 层的响应式数据流，表达“回答片段按顺序到达，并且订阅者可以请求或取消数据”。
- `SseEmitter` 是 Spring MVC 的异步 HTTP 响应接口，负责把服务端事件写进 `text/event-stream` 响应。
- `ChatSseWriter` 是两者之间的桥梁：订阅 `Flux`，把每个片段转换成 SSE 事件，再交给 `SseEmitter` 发送。

`SseEmitter` 本身不会调用模型，也不会自动把普通字符串转换成应用需要的事件协议；事件内容、完成时机和错误约定都由应用负责。

## 2. 当前接口约定

应用配置了 `/api` context path，Controller 类映射为 `/v1/chat`，流式方法映射为 `/stream`，所以完整地址是：

```http
POST /api/v1/chat/stream
Content-Type: application/json
Accept: text/event-stream
```

请求体仍然是阶段一的单轮问题：

```json
{
  "message": "请用例子解释 Java 接口。"
}
```

成功开始流后，服务端使用四种应用级事件：

| 事件名 | `data` 字段 | 含义 |
| --- | --- | --- |
| `message_start` | `requestId` | 本次回答开始 |
| `message_delta` | `content` | 一段原样保留的回答文本，可出现多次 |
| `message_completed` | `finishReason` | 正常完成 |
| `message_error` | `requestId`、`code`、`detail` | 流开始后的模型错误或超时 |

正常流程是一个开始事件、零个或多个增量事件、一个完成事件。失败流程是一个开始事件、零个或多个增量事件、一个错误事件。完成事件和错误事件互斥。

SSE 在线路上以文本帧表示；每个事件由空行结束：

```text
event: message_start
data: {"requestId":"req-123"}

event: message_delta
data: {"content":"接口用于定义一组行为。"}

event: message_completed
data: {"finishReason":"stop"}

```

在本项目中，`SseEmitter.event().name(...).data(record, MediaType.APPLICATION_JSON)` 负责设置事件名，并通过 Spring 的消息转换机制将 Java Record 序列化为 JSON。不要手工拼接 JSON 字符串。

`message_delta` 必须原样追加。空格、缩进和换行可能独立成为一个片段；如果前端去掉空白，Markdown 代码块或列表就可能被破坏。

## 3. 从请求到响应的完整数据流

```mermaid
sequenceDiagram
    participant B as 浏览器 fetch
    participant M as Spring MVC / ChatController
    participant S as LearningCoachChatService
    participant F as Flux<String>
    participant W as ChatSseWriter
    participant E as SseEmitter

    B->>M: POST JSON /api/v1/chat/stream
    M->>M: 反序列化并执行 @Valid
    M->>M: 创建 requestId、SseEmitter、Writer
    M->>S: 订阅时调用 streamReply
    S-->>M: 返回 Flux<String>
    M->>W: 订阅 Flux
    W->>E: message_start
    Note over E,M: Controller 返回前发送的内容可能先由 Spring MVC 暂存
    W->>F: request(1)
    M-->>B: 返回 SseEmitter，MVC 初始化异步响应
    E-->>B: message_start 帧
    loop 每个文本片段
        F-->>W: onNext(chunk)
        W->>E: message_delta
        E-->>B: SSE 帧
    end
    alt 模型正常结束
        F-->>W: onComplete
        W->>E: message_completed
        W->>E: complete()
    else 模型错误或空闲超时
        F-->>W: onError
        W->>E: message_error
        W->>E: complete()
    end
```

浏览器取消请求或连接写入失败时，Writer 会取消自己的 Reactor 订阅；取消向上游传播是尽力而为，模型供应商是否能立即停止已接收的生成请求，取决于客户端、网络和供应商实现。

## 4. 逐行理解 `ChatController#stream`

当前方法位于 [`ChatController.java`](../src/main/java/com/ym/yanaiagent/controller/chat/ChatController.java)：

```java
@PostMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter stream(@Valid @RequestBody ChatRequest request) {
    String requestId = UUID.randomUUID().toString();
    SseEmitter emitter = new SseEmitter(0L);
    ChatSseWriter writer = new ChatSseWriter(emitter, requestId);
    Flux.defer(() -> chatService.streamReply(request.message(), requestId))
            .publishOn(Schedulers.boundedElastic(), true, 1)
            .subscribe(writer);
    return emitter;
}
```

### `produces = TEXT_EVENT_STREAM_VALUE`

声明成功响应的媒体类型为 `text/event-stream`，提示 Spring MVC 按 SSE 响应写出。`Content-Type` 描述服务端响应，而请求体仍然是 JSON，所以请求还需要 `Content-Type: application/json`。

### `@Valid @RequestBody`

Spring MVC 会在调用方法前读取并校验 JSON。当前 `ChatRequest` 限制问题不能为空且最多 4,000 个字符。

校验发生在流开始前，此时还可以返回普通 HTTP 400 和 `ProblemDetail`。一旦 SSE 响应开始发送，HTTP 状态和响应头就不能再改成 502；后续模型错误必须用 `message_error` 事件通知客户端。

### 每个请求独立的 `requestId` 和 `SseEmitter`

每个请求各自创建 ID、Emitter 和 Writer，避免并发请求共用订阅状态。Emitter 是 MVC 异步响应的句柄：Controller 可以先返回它，后续由 Writer 继续写事件，不必让 Controller 方法一直等待模型回答。

构造函数接收毫秒数。此处的 `0L` 表示不使用 Spring MVC 异步请求的总超时；这不等于连接永远不会断开，Servlet 容器、代理、负载均衡器或网络仍可能关闭连接。当前实现另由 Service 限制模型片段之间的空闲时间。

`SseEmitter` 支持在 MVC 完成异步响应、请求超时或异步处理发生错误时注册回调。它们可能在 Servlet 容器线程触发，因此回调应该快速完成，不要在回调里执行长耗时任务。

### `Flux.defer(...)`

`defer` 把 `streamReply(...)` 的创建推迟到有人订阅 Flux 时执行。每次订阅会获取新的流，而不是在 Service 单例里提前保存某次请求的流或共享请求状态。

### `publishOn(Schedulers.boundedElastic(), true, 1)`

`SseEmitter.send(...)` 是同步写响应的调用，可能等待 Servlet 输出。这里将下游消费信号的线程切换到 Reactor 的 `boundedElastic` 调度器，避免持续的响应写操作都压在处理 HTTP 请求的线程上。

三个参数的意义：

- `boundedElastic()`：适合可能阻塞的工作所使用的 Reactor 调度器；它仍是有资源边界的共享调度器，不意味着并发数量无限。
- `true`：延迟传播上游错误，先交付队列中已收到的片段，再通知 Writer 错误终止。这样已生成的部分回答可以先显示。
- `1`：`publishOn` 的预取队列大小为 1，限制待消费片段数量。

注意：`publishOn` 改变的是下游信号处理位置，不能笼统理解成“从订阅开始的所有上游代码都被移动到了线程池”。如果在创建 Publisher 时执行了阻塞逻辑，仍需单独分析它运行在哪个线程。

`hookOnSubscribe` 是订阅建立时的回调，不能假设它也已经切换到 `boundedElastic`。当前实现会在这里发送 `message_start`；因为 Controller 可能尚未返回 Emitter，Spring MVC 会暂存早到的发送内容。这个回调应保持轻量，不要在里面做阻塞式模型调用。

### `subscribe(writer)`

这一步开始订阅。Controller 不等待模型流结束，而是返回 Emitter；后续的 `onNext`、`onError`、`onComplete` 信号交给 `ChatSseWriter`。

底层 `SseEmitter.send` 如果在 Emitter 初始化前被调用，Spring MVC 会暂存早到的发送内容并在异步处理初始化后写出。因此 Writer 可以在订阅建立时发送 `message_start`。实际服务端代码和 Spring MVC 初始化之间的早期缓冲由 Spring 管理。

## 5. `ChatSseWriter`：SSE 生命周期与订阅生命周期

[`ChatSseWriter.java`](../src/main/java/com/ym/yanaiagent/controller/chat/ChatSseWriter.java) 继承 Reactor `BaseSubscriber<String>`，把数据流的四种信号映射到 SSE：

| Reactor 信号 / 回调 | Writer 行为 |
| --- | --- |
| `hookOnSubscribe` | 生命周期回调已在 Writer 构造时注册；发送 `message_start`；成功后 `request(1)` |
| `hookOnNext(chunk)` | 发送一个 `message_delta`；发送成功后再请求下一片 |
| `hookOnComplete` | 发送 `message_completed`，然后 `emitter.complete()` |
| `hookOnError(error)` | 发送安全的 `message_error`，然后 `emitter.complete()` |

`BaseSubscriber` 允许显式控制上游需求量。当前 Writer 每成功写出一条增量事件才 `request(1)`，避免无节制地把所有模型片段都拉进下游。它与 `publishOn` 的预取队列共同形成有限的待处理缓冲，但不意味着端到端网络级别的严格背压。

Writer 在订阅建立时注册以下回调：

```java
emitter.onCompletion(this::cancel);
emitter.onError(error -> cancel());
emitter.onTimeout(this::cancel);
```

含义是：当 Servlet 异步响应完成、超时或出现异步处理错误时，取消对应的 Flux 订阅。每个 Writer 只持有自己请求的 Emitter 和订阅，取消一个客户端不会主动取消其他客户端的订阅。

写事件的代码是：

```java
emitter.send(SseEmitter.event()
        .name(name)
        .data(data, MediaType.APPLICATION_JSON));
```

`SseEmitter.event()` 提供标准 SSE 字段的 Builder；`name` 形成 `event:` 行，`data` 形成 `data:` 行。当前没有设置 SSE `id` 或 `retry`，所以没有应用级事件重放游标或重连间隔策略。

### 完成、模型错误和连接错误不是一回事

1. **模型正常结束**：发送 `message_completed`，再调用 `emitter.complete()`。
2. **模型错误、空回答或流空闲超时**：Service 把错误映射为安全的应用异常；Writer 发送 `message_error`，再正常结束 SSE 响应。不要把供应商异常、密钥或内部堆栈塞进事件。
3. **客户端断开或发送失败**：`send` 可能抛出 `IOException`；Writer 取消订阅，不再尝试向同一连接发送错误帧。
4. **响应已经不可写**：Spring MVC 可能报告 `AsyncRequestNotUsableException`。此时不能再追加 `ProblemDetail`，全局处理器只做必要清理/记录，不要二次写响应。

模型失败发生在 SSE 开始之后时，HTTP 状态仍是已经提交的成功状态；错误信息是 `message_error` 事件。只有开始流之前的请求体错误、参数校验错误等，才适合返回普通的 HTTP 错误状态和 Problem Details。

## 6. 超时、连接关闭和资源管理

当前项目把两类超时分开：

| 超时 | 当前设置 | 作用 |
| --- | --- | --- |
| MVC 异步请求总时限 | `new SseEmitter(0L)` | 不由此 Emitter 设置总时限；不代表无限连接 |
| 模型流空闲时限 | `app.chat.stream-idle-timeout`，默认 `60s` | 等待第一个文本片段或后续片段超过时限时产生模型错误 |

Service 中的 `Flux.timeout(Duration)` 是**空闲超时**，不是“整个回答最长 60 秒”。只要片段持续到达，总耗时可以超过 60 秒。反过来，客户端和中间代理仍可能有自己的空闲或总时限。

连接取消的典型路径：

```text
浏览器 AbortController.abort()
        ↓
浏览器关闭 fetch 响应读取/连接
        ↓
Servlet 容器在写入失败或异步生命周期回调时发现连接不可用
        ↓
SseEmitter 回调或 emitter.send 异常
        ↓
ChatSseWriter.cancel()
        ↓
Reactor 取消上游订阅（尽力而为）
```

服务端通常不能在浏览器调用 `abort()` 的瞬间就得到一个“已取消”消息。只在模型生成期间才发现断开时，取消会晚于用户点击；而模型供应商收到取消后是否立刻停止计费/推理也由其协议和实现决定。

长期打开的 SSE 连接仍会占用连接、Emitter、订阅和相关缓冲资源。实际服务需要结合并发限制、应用/代理超时、观测指标和清理回调设计，不要把“异步”误解为“零资源”。

## 7. 为什么这里用 `POST + fetch`，而不是浏览器 `EventSource`

浏览器原生 `EventSource` 是方便的 SSE 客户端，但它以 URL 建立 GET 连接，不能像 `fetch` 一样携带 JSON 请求体和自定义请求头。当前聊天接口需要用 POST 提交 JSON，因此前端使用 `fetch` + `ReadableStream`，并用 `AbortController` 取消请求。

这也带来一个区别：原生 `EventSource` 有自己的断线重连行为；`fetch` 读取流不会自动按 SSE 的 `retry` / `Last-Event-ID` 机制重连。本项目当前也没有给事件设置 `id`，没有实现断点续传或历史回放。不要对失败的 POST 流进行无脑自动重试：它可能再次调用模型并产生额外开销。

客户端解析时还要记住：一次 `reader.read()` 可能只拿到半个事件，也可能一次拿到多个事件。应使用增量 `TextDecoder`，保留未完成的缓冲区，按 SSE 空行边界解析，而不是把“网络 Chunk”等同于“完整事件”。

## 8. 为什么不直接让 Controller 返回 `Flux`

Spring WebFlux Controller 常见写法是返回 `Flux<ServerSentEvent<T>>`，让 WebFlux 的响应处理链把 Publisher 转成事件流；本项目使用 Spring MVC，使用 `SseEmitter` 是一种符合当前 Web 栈的异步响应方式。

选择的关键不是“哪个 API 更先进”，而是应用使用哪一种 Web 运行模型，以及希望在控制器与响应式 Publisher 之间承担多少适配工作。一个 MVC 项目只为了一个 SSE 接口而迁移到 WebFlux，会同时改变运行模型、依赖和调用约定，不是阶段二的必要条件。

## 9. 本项目的实现位置与阅读顺序

建议按下面顺序对照代码：

1. [`ChatController#stream`](../src/main/java/com/ym/yanaiagent/controller/chat/ChatController.java)：HTTP 映射、Emitter 创建、Flux 订阅和调度器。
2. [`ChatSseWriter`](../src/main/java/com/ym/yanaiagent/controller/chat/ChatSseWriter.java)：生命周期回调、增量发送、背压请求、完成/错误/断连处理。
3. [`LearningCoachChatServiceImpl#streamReply`](../src/main/java/com/ym/yanaiagent/service/chat/impl/LearningCoachChatServiceImpl.java)：Spring AI `ChatClient` 流、空回答判断、空闲超时和异常映射。
4. [`ChatStreamEvent`](../src/main/java/com/ym/yanaiagent/model/vo/chat/ChatStreamEvent.java)：应用对外的开始、增量、完成和错误事件数据。
5. [`GlobalExceptionHandler`](../src/main/java/com/ym/yanaiagent/exception/GlobalExceptionHandler.java)：流开始前的普通错误响应，以及已不可写异步响应的处理。

现有测试也覆盖了关键边界：

- `ChatControllerTest#streamsNamedEventsAndEscapesNewlinesInJson`
- `ChatControllerTest#flushesFirstDeltaWhileModelIsStillGenerating`
- `ChatControllerTest#terminatesPartialAnswerWithErrorAndOriginalRequestId`
- `ChatControllerTest#rejectsInvalidInputBeforeStartingStream`
- `ChatControllerTest#doesNotWriteProblemDetailAfterStreamDisconnects`
- `ChatSseWriterTest#disconnectBeforeFirstDeltaCancelsOnlyThatRequest`
- `ChatSseWriterTest#writeFailureCancelsUpstreamAndDoesNotSendAnotherEvent`

可以用下面命令手动观察 SSE 事件；需要先准备好本地模型配置：

```bash
curl -N http://localhost:8123/api/v1/chat/stream \
  -H 'Content-Type: application/json' \
  -H 'Accept: text/event-stream, application/problem+json' \
  -d '{"message":"用一个例子解释 Java 接口。"}'
```

`-N` 禁止 curl 缓冲输出，便于观察事件逐步到达。`curl` 看到增量只能证明服务端有分段写出；浏览器是否即时显示，还受到前端解析、状态更新和代理缓冲的影响。

## 10. 常见误解与排查

| 现象 / 误解 | 正确认知或排查方向 |
| --- | --- |
| 一个 `read()` 就是一个 SSE 事件 | 网络读取 Chunk 与 SSE 空行分帧无关；客户端必须缓存并拼接。 |
| 返回 `SseEmitter` 后会占用原请求线程直到完成 | MVC 使用 Servlet 异步请求处理；Controller 可以先返回，但连接和流资源仍然存在。 |
| `SseEmitter` 会自动取消模型请求 | 不会。应用需要把客户端断开、Emitter 生命周期与 Reactor `Subscription.cancel()` 连接起来。 |
| 模型出错时再返回 HTTP 502 | 如果响应已开始，状态码和响应头已提交；使用 `message_error`。 |
| 捕获断连后还能写一个错误事件 | 写入已失败或响应不可用时应停止写入；二次写入会产生更多异常。 |
| `0L` 表示连接不会超时 | 只是不由该 Emitter 设置 MVC 总超时；容器、代理和网络仍可结束连接。 |
| `boundedElastic` 让所有代码都在后台运行 | `publishOn` 影响其后的信号消费，不应假设它移动了上游订阅和所有初始化工作。 |
| `Flux` 有背压，浏览器就一定能及时看到数据 | 应用的 demand 控制、Servlet 写入、代理缓冲和浏览器读取是不同环节。 |
| 任意 SSE 接口都该用 `EventSource` | 当前接口需要 POST JSON，使用 `fetch` 流读取更合适。 |

排查顺序建议：

1. 先确认请求路径、请求 JSON、`Accept` 和 `Content-Type` 是否正确。
2. 观察响应头是否为 `text/event-stream`，以及 `message_start` 是否到达。
3. 区分流开始前的 HTTP `ProblemDetail` 与流开始后的 `message_error`。
4. 先查看服务端**第一个异常**。`AsyncRequestNotUsableException` 往往表示响应已经不能写，不一定是模型调用的根因。
5. 若服务端看到 `message_delta`，浏览器没有逐步显示，再检查 fetch 缓冲解析、状态更新和反向代理缓冲。

## 11. 核心记忆

- SSE 是 HTTP 上的单向事件流；事件边界由协议分隔符决定，不由 TCP 或 `reader.read()` 决定。
- `Flux` 表达模型输出流，`SseEmitter` 管理 Spring MVC 异步响应，Writer 负责桥接两者。
- 正常完成、模型错误和客户端断连是三种不同的终止路径。
- 流开始前可以用 HTTP 状态表达错误；流开始后应使用约定的错误事件。
- 超时、取消、背压和断连清理必须贯穿模型流、Writer、Emitter、Servlet 容器与浏览器。

## 参考资料

- [Spring Framework `SseEmitter` Javadoc](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/servlet/mvc/method/annotation/SseEmitter.html)
- [Spring Framework `ResponseBodyEmitter` Javadoc](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/servlet/mvc/method/annotation/ResponseBodyEmitter.html)
- [Servlet `AsyncContext.setTimeout`](https://jakarta.ee/specifications/servlet/6.1/apidocs/jakarta.servlet/jakarta/servlet/asynccontext)：0 或负数表示不设置异步请求超时。
- [Spring MVC asynchronous requests](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html)
- [HTML Living Standard: Server-sent events](https://html.spec.whatwg.org/multipage/server-sent-events.html)
- [Project Reactor reference guide](https://projectreactor.io/docs/core/release/reference/)
