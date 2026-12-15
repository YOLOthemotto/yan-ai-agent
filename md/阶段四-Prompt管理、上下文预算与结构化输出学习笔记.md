# 阶段四：Prompt 管理、上下文预算与结构化输出学习笔记

[阶段二](阶段二-SSE流式输出与SseEmitter学习笔记.md)解决了怎样逐段显示回答，[阶段三](阶段三-会话管理与消息持久化学习笔记.md)让用户可以在同一会话里继续追问。现在试着在一个会话里连续做三件事。

1. 选择「概念讲解」，输入「Java 接口和抽象类有什么区别？」
2. 切换到「循序辅导」，输入「支付渠道这个例子我还是不会设计，先给我一点提示。」
3. 切换到「模拟面试」，输入「就刚才的设计考考我。」

第三轮既要理解「刚才的设计」，又要改用面试官的方式提问。**本轮的 System Prompt 决定如何回答，Session 历史提供对话背景。** 两者可以独立改变。这也是阅读 [LearningCoachChatServiceImpl](../src/main/java/com/ym/yanaiagent/service/chat/impl/LearningCoachChatServiceImpl.java) 时最值得追踪的两条线。

## 1. 先看一次请求

假设业务会话已经存在，用户选择了模拟面试。打开浏览器开发者工具的 Network，找到以 `messages/stream` 结尾的 POST 请求。请求体应类似下面这样。

```json
{"message":"就刚才的设计考考我。","mode":"INTERVIEW"}
```

```mermaid
sequenceDiagram
    participant UI as React 聊天页面
    participant C as ConversationController
    participant B as ConversationService
    participant S as LearningCoachChatServiceImpl
    participant A as Session Advisors
    participant M as ChatModel
    UI->>C: 会话 ID + message + mode
    C->>B: startTurn(id, message)
    B-->>C: sessionId、助手消息 ID
    C->>S: streamReply(message, requestId, sessionId, mode)
    S->>S: 选择本轮 System Prompt
    S->>A: 带 sessionId 的 ChatClient 请求
    A->>A: 召回活跃历史、记录用户消息
    A->>M: 系统指令 + 历史 + 当前问题
    M-->>A: 流式响应
    A-->>S: 响应片段
    S-->>C: Flux<String>
    C-->>UI: SSE 增量
    A->>A: 正常回合结束时检查压缩条件
    C->>B: 保存回答和最终状态
```

图中省略了异常和取消分支。注意三个 ID 的用途。URL 中的 `id` 用来找到业务会话，`sessionId` 由后端映射到模型历史，`requestId` 用来串联本次请求的日志。切换模式不会创建新 Session，前端也无需重新上传整段历史。

| 入口 | 接收 `mode` | 加载会话历史 | 返回形式 |
| --- | --- | --- | --- |
| `POST /api/v1/chat` | 可选 | 否 | JSON 中的回答文本 |
| `POST /api/v1/chat/stream` | 可选 | 否 | SSE |
| `POST /api/v1/conversations/{id}/messages/stream` | 可选 | 是 | SSE |
| `POST /api/v1/chat/structured` | 固定使用概念讲解模板 | 否 | JSON 中的学习拆解对象 |

## 2. 从下拉框到 System Prompt

前端项目中，按 `src/features/chat` 下的文件顺序阅读。

| 文件 | 阅读重点 |
| --- | --- |
| `components/PromptComposer.tsx` | 用户选择模式后更新输入提示，创建会话和生成回答期间禁用选择器 |
| `components/ChatWorkspace.tsx` | `useState` 保存当前选择，新问题和重试都会使用它 |
| `useChat.ts` | `ask` 将问题、目标会话和本轮模式交给请求函数 |
| `api/chatApi.ts` | `JSON.stringify({ message, mode })` 在 `mode` 为 `undefined` 时省略该字段 |

「跟随默认」和「概念讲解」目前看起来效果相同。把后端 `default-mode` 改成 `TUTOR` 后，前者会使用循序辅导，后者依旧明确发送 `EXPLAIN`。这就是保留两个选项的原因。

页面切换会话或新建会话时沿用当前选择，刷新页面后恢复「跟随默认」。重试会使用点击重试时的选择。当前业务消息没有持久化模式，打开旧会话不能从选择器推断历史回答用了哪套模板。

后端由 [CoachMode](../src/main/java/com/ym/yanaiagent/model/enums/CoachMode.java) 定义取值。以「Java 接口」为主题，可以用下表判断教学方向是否符合预期。具体措辞由模型生成。

| 选项 | 枚举 | 模板 | 期望行为 |
| --- | --- | --- | --- |
| 概念讲解 | `EXPLAIN` | [explain.txt](../src/main/resources/prompts/coach/v1/explain.txt) | 先说明接口定义行为约定，再给一个小例子 |
| 循序辅导 | `TUTOR` | [tutor.txt](../src/main/resources/prompts/coach/v1/tutor.txt) | 让你先找出不同支付渠道共有的操作 |
| 模拟面试 | `INTERVIEW` | [interview.txt](../src/main/resources/prompts/coach/v1/interview.txt) | 先提一道设计题，等你作答后点评追问 |

在 `prompt(...)` 方法里，`mode == null` 时读取配置。接下来 `.system(prompts.text(selected))` 传入教学规则，`.user(message)` 单独传入用户问题。前端只能选择枚举值，模板路径和公共规则由服务端管理。

## 3. 企业项目怎样管理 Prompt

### 3.1 把 `.txt` 放进 `resources` 可以用于生产吗

可以。把稳定的文本资源放进 classpath，随应用构建和发布，是 Spring 项目常用的资源管理方式。当前模板是静态文本，用 UTF-8 `.txt` 就够了。需要变量替换、条件或循环时，再选择合适的模板引擎和语法。仅仅更换文件后缀不会自动执行模板渲染。

[CoachPrompts](../src/main/java/com/ym/yanaiagent/prompt/CoachPrompts.java) 启动时读取 [base.txt](../src/main/resources/prompts/coach/v1/base.txt)，再遍历枚举加载各模式文件，把组合结果放入 `EnumMap`。每轮请求只查表。公共规则改一次，三种模式都能使用。缺文件或空文件会在创建 Bean 时暴露，避免等到用户选中某个模式才发现问题。

`ClassPathResource.getContentAsString(UTF_8)` 也适用于打进 JAR 的资源。开发机上的 `src/main/resources` 是源码目录，部署后应用通常只能通过 classpath 找到这些文件。直接依赖开发目录的文件路径会导致本地可运行、打包后找不到文件。

### 3.2 如何选发布方式

| 日常需求 | 推荐起点 | 需要处理的成本 |
| --- | --- | --- |
| 工程师维护，规则随功能发布 | Git 管理版本目录，随 JAR 发布 | 新增模板需重新构建发布 |
| 同一制品内切换已打包版本 | 配置选择版本，重启实例 | 多实例切换期间需追踪版本 |
| 运营独立发布、租户差异、在线实验 | 评估配置中心或专用 Prompt 管理平台 | 权限、审批、快照、缓存、故障回退和审计 |

例如要改进面试追问，先复制完整 `v1` 为 `v2`，只改 `interview.txt`，用相同的问题和模型比较两版。重点检查是否一次只问一道题、是否根据上一轮回答追问。保留 `v1` 随包发布，发现退化时把配置切回 `v1` 并重启。当前仓库只包含 `v1`，直接配置 `v2` 会启动失败。

发布后建议保持同一版本的内容不变。若直接覆盖 `v1`，两次请求即使都记录了 `v1`，也可能使用不同文本。排查时还需要结合应用构建版本和模型版本。模板中不要写凭据、生产数据或异常栈。当前实现未对用户主动粘贴的敏感内容做自动脱敏。

## 4. 为什么这些类放在不同的包

这个项目已经有 `config/sessionmemory` 和 `advisor`。沿用现有分层，可以根据「什么原因会让我修改这个文件」判断归属。

| 变化 | 对应位置 | 生命周期 |
| --- | --- | --- |
| 增加配置项、修改默认值 | [config.chat.CoachChatProperties](../src/main/java/com/ym/yanaiagent/config/chat/CoachChatProperties.java) | 启动时绑定和校验配置 |
| 注册配置和模板 Bean | [config.chat.CoachChatConfiguration](../src/main/java/com/ym/yanaiagent/config/chat/CoachChatConfiguration.java) | Spring 容器初始化 |
| 调整模板读取、组合方式 | [prompt.CoachPrompts](../src/main/java/com/ym/yanaiagent/prompt/CoachPrompts.java) | 多个请求共享已加载的模板 |
| 修改模型调用的用量记录 | [advisor.CoachUsageAdvisor](../src/main/java/com/ym/yanaiagent/advisor/CoachUsageAdvisor.java) | 每次模型调用携带独立的请求编号、模式和尝试次数 |
| 调整聊天流程、是否使用 Session 或重试 | `service.chat.impl.LearningCoachChatServiceImpl` | 单例服务编排每一轮调用 |

`CoachPrompts` 可以共享，因为加载完成后只读取模板。`CoachUsageAdvisor` 持有本次调用的信息，结构化重试还会改变 `attempt`。若把这些信息写进单例 Service 的可变成员，两个同时发送的请求可能相互覆盖。包名体现代码职责，Bean 的生命周期则取决于它保存的状态。

## 5. 为什么页面历史比模型历史长

阶段三把业务消息和 Spring AI Session 事件分别保存。浏览器展示业务消息，模型调用读取 Session 的活跃历史。阶段四在两个时间点控制历史规模。

### 5.1 调用前的 Recall

```java
.memory(memory -> memory.eventFilter(EventFilter.lastN(properties.recallEvents())))
```

默认取最近 20 个活跃事件。假设每轮只有一个用户事件和一个助手事件，20 个事件约等于 10 轮。若出现中断或工具事件，事件数和轮数的关系就会变化。

把 `recall-events` 调为 `2`，在新会话中依次询问 A、B、C。假设前两轮都正常结束且没有其他事件，到 C 时，模型可见 B 的问题和回答、本轮问题 C 以及系统指令。页面仍能展示 A。提高召回数可以读到更多仍处于活跃视图内的事件。

### 5.2 回合结束后的 Compaction

`TokenCountTrigger` 检查估算用量是否达到阈值，`WindowCompactionStrategy` 决定保留哪些内容。两者共享同一个 `JTokkitTokenCountEstimator` 和 `history-token-budget`，默认 4,000。当前策略按完整回合保留最近的历史，不额外请求模型生成摘要。

假设预算为 100，三轮分别占 35、40、45 个估算 Token，且没有其他固定内容。总量 120 触发压缩。从最新轮往前取，45 + 40 = 85 可以保留，再加入 35 就超出了预算。因此下一次活跃历史只包含后两轮。原始事件仍然存在，提高 `recall-events` 也不会把已经被压缩覆盖的旧事件重新放回活跃历史。

**4,000 是历史预算目标。** 最新一轮即使单独超出预算也会保留。系统指令、当前问题、输出格式说明和预留的回答长度都会占用模型上下文。选择模型时要为这些部分另外留空间。请求里的 4,000 字符限制使用长度校验，与 4,000 Token 的计算单位不同。

### 5.3 单轮接口为什么不安装 Session Advisors

`ChatClient` 可以复用。只有拿到 `sessionId` 的流式请求才追加 `sessionAdvisors` 和 `SessionAdvisors.session(sessionId)`。前者安装历史处理逻辑，后者传入本次要使用的 Session。这样普通单轮接口无需提供 Session ID，也不会读取其他会话的历史。

## 6. 从日志分辨估算量和实际用量

`CoachUsageAdvisor` 同时实现 `CallAdvisor` 和 `StreamAdvisor`。同步调用在响应返回时读取 `Usage`，流式调用保存最近一次有效的 `Usage`，在流结束时记录。某些供应商只在末尾发送累计数据，直接累加每个片段的用量可能重复计算。

| 日志字段 | 含义 |
| --- | --- |
| `requestId`、`attempt` | 定位一次请求，区分结构化输出的两次尝试 |
| `promptVersion`、`mode` | 实际使用的模板版本和模式，包括服务端选择的默认模式 |
| `estimatedPromptTextTokens` | 对 Advisor 当时可见的各条消息文本分词并求和 |
| `modelPromptTokens`、`modelCompletionTokens` | 供应商报告的输入和输出用量，缺少有效报告时为 `null` |

模型分词器、消息包装、后续追加的格式说明都可能影响差异。`null` 表示没有取得可用数值，不能按免费调用处理。可用估算值辅助控制上下文，用供应商报告和账单核对费用。

## 7. 结构化输出怎样变成 Java 对象

聊天页面可以直接展示 Markdown。若要把结论、要点和练习分别放进三个控件，解析自然语言里的标题和分隔符很容易出错。为此，项目提供了独立的同步接口。

```bash
curl -sS http://localhost:8123/api/v1/chat/structured \
  -H 'Content-Type: application/json' \
  -d '{"message":"用支付渠道解释 Java 接口，并给一个小练习。"}'
```

下方是 `data.answer` 的示例，省略了外层响应和 `data.requestId`。

```json
{
  "summary": "接口定义支付行为，各渠道提供各自的实现。",
  "keyPoints": ["调用方依赖接口", "不同渠道实现同一方法"],
  "exercise": "设计一个 Payment 接口，并写两个实现类。"
}
```

跟进 [ChatController](../src/main/java/com/ym/yanaiagent/controller/chat/ChatController.java) 的 `structured` 和 Service 的 `structuredReply`，可以看到三层检查。

1. **输入校验**。`@Valid` 检查用户问题非空且不超过 4,000 字符。无效请求在调用模型前返回 HTTP 400。
2. **输出转换**。`.call().entity(StudyBreakdown.class)` 让 Spring AI 根据目标类型提供格式说明，再把模型输出转换为 [StudyBreakdown](../src/main/java/com/ym/yanaiagent/model/vo/chat/StudyBreakdown.java)。无法解析的 JSON 会进入转换异常分支。
3. **字段校验**。`validator.validate(answer)` 检查结论和练习非空且各不超过 600 字符，要点为 1 到 5 项，每项非空且不超过 400 字符。`["  "]` 是合法 JSON，也能转换为字符串列表，但会违反元素上的 `@NotBlank`。

结果为空、JSON 转换失败或字段不合格时，应用最多再请求一次，沿用原问题和同一个 `requestId`。第二次仍失败会返回 HTTP 502。其他运行时异常直接进入模型错误处理。这里的次数指 Service 的尝试次数，底层客户端可能另有网络重试策略。

类型和字段校验不能证明答案事实正确。比如「Java 类可以同时继承多个父类」完全可能通过字符串长度检查。上线时还应单独评估内容准确性。

## 8. 动手验证

### 8.1 先运行不需要真实模型的测试

在后端根目录运行下面的命令。

```bash
./mvnw -Dtest=LearningCoachChatServiceImplTest,ChatControllerTest,ChatSseWriterTest test
```

[Service 测试](../src/test/java/com/ym/yanaiagent/service/chat/impl/LearningCoachChatServiceImplTest.java) 使用模拟的 `ChatModel` 和真实的 `ChatClient`、内存 Session、Bean Validation。建议先读这三个用例。

| 方法 | 观察点 |
| --- | --- |
| `recallsOnlyRecentEventsAndNeverAttachesSessionHistoryToStatelessCalls` | 直接检查提交给模型的消息列表，比根据模型回答猜测它记住了什么更可靠 |
| `compactsActiveHistoryOnTokenBudgetWhileKeepingOriginalEvents` | 比较 `EventFilter.active()` 与 `EventFilter.all()` 的结果 |
| `retriesMalformedJsonAndReturnsValidatedRecord` | 第一次故意返回无效 JSON，第二次返回可转换的对象 |

[Controller 测试](../src/test/java/com/ym/yanaiagent/controller/chat/ChatControllerTest.java) 覆盖模式透传和结构化响应字段。前端可在独立仓库运行 `npm test`，查看 `tests/chatStream.test.mjs` 如何验证三种模式以及省略 `mode` 的请求体。

### 8.2 对照真实请求和日志

按 [README](../README.md) 启动本地服务并配置可用模型。以下实验会消耗模型额度。可以临时在本地配置中使用下列值，重启后生效。

```yaml
app:
  chat:
    prompt-version: v1
    default-mode: TUTOR
    recall-events: 2
    history-token-budget: 4000
    stream-idle-timeout: 60s
```

1. 在页面选择「跟随默认」发送问题。Network 中应省略 `mode`，日志应记录 `mode=TUTOR`。
2. 在原会话改选「模拟面试」。观察 URL 中的会话 ID 保持不变，请求体出现 `INTERVIEW`，日志中的 `requestId` 更新。
3. 完成三轮问答，在 `CoachUsageAdvisor.estimatePrompt` 设置断点，检查 `request.prompt().getInstructions()`，与页面历史对比。只在本地使用无敏感内容的样例。
4. 调用结构化接口，检查 `data.answer.keyPoints` 是否为数组。对照日志确认它使用 `EXPLAIN`。实验结束后移除临时配置并重启。

## 9. 复习与参考

能独立解释以下现象，就掌握了这一阶段最重要的边界。

- 为什么只改后端默认模式就能影响部分用户，而显式选择模式的用户不受影响？
- 为什么增大 Recall 窗口无法恢复已经被 Compaction 覆盖的历史？
- 为什么 JSON 能成功反序列化，仍然需要 Bean Validation 和内容评估？

项目版本以 [pom.xml](../pom.xml) 为准。Spring AI `2.1.0` 的具体行为可在 IDE 中跳转到 `SessionMemoryAdvisor.before`、`SessionTurnAdvisor.compactIfTriggered`、`WindowCompactionStrategy.compact` 和 `BeanOutputConverter.convert` 阅读。以下官方文档用于理解通用机制，在线版本可能随框架更新。

- [Spring Framework 资源抽象和 ClassPathResource](https://docs.spring.io/spring-framework/reference/core/resources.html)
- [Spring Boot 外部化配置](https://docs.spring.io/spring-boot/reference/features/external-config.html)
- [Spring AI Prompt 和模板](https://docs.spring.io/spring-ai/reference/api/prompt.html)
- [Spring AI 结构化输出转换器](https://docs.spring.io/spring-ai/reference/api/structured-output-converter.html)
