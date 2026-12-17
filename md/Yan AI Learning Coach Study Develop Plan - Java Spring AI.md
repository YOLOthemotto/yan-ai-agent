# 个人 AI 学习教练 Agent：Java + Spring AI 开发规划

> 项目代号：Yan AI Learning Coach  
> 项目定位：一个能够回答问题、管理个人知识库、制定学习计划、检查学习成果，并逐步具备任务执行能力的个人 AI 学习教练。  
> 后端路线：Java 21 + Spring Boot 4.2 + Spring AI 2.1  
> 开发方式：Vibe Coding + 人工理解、审查和验收。  
> 核心原则：**先完成可靠的 AI 对话闭环，再逐阶段引入 Session、RAG、Tools、Workflow、Memory、MCP 和 Multi-Agent。**

本文是 Python 版开发规划的 Java / Spring AI 对照版本。前端技术栈保持不变，后端实现采用 Spring Boot 与 Spring AI 的原生方式，不为了“对应 Python 文件”而复制 Python 项目结构。

**项目隔离约束：** Java 后端位于当前仓库；Java 前端必须独立创建在 `/Users/yancenxin/WebstormProjects/yan-ai-learning-coach-java-frontend`，不要放入当前仓库，也不要修改或复用 Python 版前端目录。该目录名需与 Python 版明确区分；启动前核对两套前端的 Vite 端口和 API Base URL，必要时为 Java 版设置独立端口及 `VITE_API_BASE_URL`。本规划不要求现在创建前端，只规定后续创建位置。

---

## 0. 项目目标与开发原则

### 0.1 项目要解决的问题

用户学习 Java、Python、数据库和 AI 应用开发时，常见问题包括：

- 技术资料分散在 PDF、Markdown、网页和代码仓库中，难以统一检索。
- 普通聊天机器人不了解用户正在学习的技术、历史进度和薄弱点。
- 学习计划制定后缺少持续跟进，也无法根据掌握程度调整。
- 出题、批改、错题记录和复习安排需要大量手工操作。
- AI 回答缺少资料来源、执行轨迹和质量评估。

最终目标不是制作一个只会调用模型的演示，而是逐步构建一个可以：

1. 使用个人资料回答问题。
2. 保存会话与学习记录。
3. 制定和调整学习计划。
4. 通过受控 Tools 执行业务操作。
5. 执行可追踪、可恢复的多步骤工作流。
6. 对回答、检索和 Agent 行为进行评估。

### 0.2 当前项目基线

当前 Java 仓库已经具备以下基础：

- Java 21。
- Spring Boot 4.2.0。
- Spring AI 2.1.0。
- Spring MVC / `spring-boot-starter-webmvc`。
- OpenAI-compatible Chat Model，聊天接口使用 Responses API。
- Spring AI Session JDBC。
- PostgreSQL + pgvector。
- Spring AI `ChatClient`、`Advisor`、`QuestionAnswerAdvisor`。
- `@Tool` 和现有文件操作工具。
- H2、PostgreSQL Session 配置和本地 pgvector Docker Compose。

因此不需要重新创建后端，也不需要再次实现一个基础聊天 Demo。应先审查现有 `LoveApp`、Session、RAG 和 Tool 实现，再把这些实验能力逐步整理成可维护的学习教练业务。

### 0.3 最终产品能力

| 模块 | 最终能力 | 引入阶段 |
|---|---|---|
| AI 对话 | 多轮对话、流式输出、Markdown、代码高亮 | 阶段 1–2 |
| 会话管理 | 创建、切换、重命名、删除、历史消息 | 阶段 3 |
| 学习资料库 | 上传、解析、切片、Embedding、检索、引用 | 阶段 5 |
| 学习计划 | 创建学习目标、拆分任务、跟踪进度 | 阶段 6 |
| Tool Calling | 查询计划、创建任务、记录错题 | 阶段 7 |
| Agent Workflow | 多步骤状态流转、条件分支、暂停和恢复 | 阶段 8 |
| Memory | 学习偏好、阶段进度、薄弱点 | 阶段 9 |
| 测验与复习 | 出题、批改、错题记录、间隔复习 | 阶段 10 |
| MCP | 连接外部工具或暴露项目能力 | 阶段 11 |
| Multi-Agent | Planner、Tutor、Research、Quiz 等角色协作 | 阶段 12，选做 |
| 评估与观测 | Token、延迟、检索质量、工具执行和回答质量 | 阶段 13 |

### 0.4 开发原则

1. **阶段交付**：一次只完成一个可验收能力。
2. **复用当前代码**：优先理解并收敛已有 `LoveApp`、`RagService`、Session 配置和 Tools。
3. **先理解再抽象**：先用 `ChatClient` 理解消息、Prompt、流式、结构化输出和 Tool Calling。
4. **模型与业务解耦**：模型供应商、Base URL、模型名和密钥只通过配置注入。
5. **Spring 方式组织代码**：构造器注入、DTO/Record、Feature Package、`ProblemDetail`、可测试组件。
6. **数据可信**：RAG 必须返回真实来源，没有依据时不能编造引用。
7. **最小权限**：Tools 只开放明确允许的业务动作，写操作必须验证并按需确认。
8. **可测试、可回滚**：每个阶段有自动化测试、手工验收和迁移脚本。
9. **先单 Agent，再 Multi-Agent**：复杂 Agent 架构不是起点。
10. **保持 Java 与 Python 可对照**：学习共同概念时，对比 Spring AI 与 LangChain/LangGraph，而不是强行使用同样目录。
11. **按新手节奏推进**：每阶段先说明要解决的问题和关键概念，再做最小可运行练习；验收后再叠加复杂度。阶段 1 的聊天应用是 AI 应用基础，不等于 Agent；Tool Calling 和显式 Workflow 到阶段 7–8 再引入。

### 0.5 第一阶段不做什么

- 注册登录、多租户和完整 RBAC。
- 文件解析、RAG、MCP、Multi-Agent。
- Redis、消息队列和微服务拆分。
- 任意代码或 Shell 执行。
- 多模型市场、复杂路由和计费。
- 为了追求架构对称而预建大量暂时不用的目录。

---

## 1. 技术选型

### 1.1 推荐技术栈

| 层次 | 技术 | 用途 | 何时引入 |
|---|---|---|---|
| 前端 | React + TypeScript | 页面和交互 | 阶段 1 |
| 前端构建 | Vite | 开发和构建 | 阶段 1 |
| 路由 | React Router | 页面路由 | 页面超过一个时 |
| UI | shadcn/ui + Tailwind CSS | 组件和样式 | 阶段 1 |
| 服务端状态 | TanStack Query | 请求、缓存、重试、失效 | 阶段 3 |
| 客户端状态 | React state；必要时 Zustand | 局部 UI 状态 | 后置 |
| 后端 | Java 21 + Spring Boot 4.2 | Web、配置、依赖注入、验证、部署 | 已有 |
| AI 框架 | Spring AI 2.1 | 模型、Prompt、Advisor、RAG、Tools、Session | 已有 |
| AI 客户端 | `ChatClient` | 同步、流式、结构化输出、Tool 调用 | 阶段 1–7 |
| AI 扩展 | `Advisor` | Prompt、Session、RAG、日志、上下文增强 | 按需 |
| API | Spring MVC | REST 和 SSE | 阶段 1–2 |
| 校验 | Jakarta Validation | 请求、配置和 Tool 参数校验 | 阶段 1 |
| 配置 | `@ConfigurationProperties` / Profiles | 模型、数据库和 AI 组件配置 | 阶段 0 |
| 会话 | Spring AI Session API + JDBC | 会话事件、历史与压缩 | 已有基础 |
| 业务数据访问 | MyBatis + JDBC | 学习计划、任务、测验等业务数据 | 阶段 3 |
| 数据库迁移 | Flyway | PostgreSQL 和表结构版本管理 | 阶段 3 |
| 关系数据库 | PostgreSQL | 用户、会话元数据、消息关联、计划、记录 | 已有 |
| RAG | Spring AI `VectorStore` + pgvector | 文档向量和语义检索 | 已有基础 |
| 文档解析 | Spring AI DocumentReader / Apache Tika，按需 | PDF、Markdown、TXT | 阶段 5 |
| Tool Calling | Spring AI `@Tool` / `ToolCallback` | 受控业务动作 | 阶段 7 |
| Workflow | Spring 状态对象 + 显式应用编排 | 多步骤流程 | 阶段 8 |
| MCP | Spring AI MCP Client / Server | 外部工具标准协议 | 阶段 11 |
| 观测 | Micrometer + Actuator + OpenTelemetry | Trace、指标和日志关联 | 阶段 13 |
| 测试 | JUnit 5/6、AssertJ、Spring Boot Test、Testcontainers | 单元、切片、集成测试 | 全阶段 |
| 部署 | Docker Compose / Dockerfile | 本地 PostgreSQL 和后续部署 | 逐步加入 |

### 1.2 关键选型说明

#### 为什么继续使用 pgvector

当前项目已经使用 `spring-ai-starter-vector-store-pgvector` 和 `pgvector/pgvector` 容器。对于个人学习项目，业务数据与向量数据共用一个 PostgreSQL 实例可以降低基础设施复杂度。

- PostgreSQL 保存会话、学习计划、任务和测验。
- pgvector 保存文档 Chunk 向量和检索元数据。
- `VectorStore` 隔离向量库 API，后期如需迁移到 Qdrant，不需要重写全部业务逻辑。

Qdrant 作为选做替代方案，在 pgvector 明确出现性能、规模或功能限制前不引入。

#### 为什么使用 Session API

Spring AI 2.1 已提供 Session API。当前项目使用：

- `SessionService`
- `SessionAdvisors`
- `SessionAdvisors.session(sessionId)`
- JDBC Session Repository

新代码不再使用旧的 `ChatMemory` / `MessageChatMemoryAdvisor` 方案，避免学习已经被替代的 API。

#### Chat API 固定为 Responses

当前聊天模型配置采用 OpenAI Responses API。新代码继续通过配置固定：

```yaml
spring:
  ai:
    openai:
      chat:
        api: responses
```

普通 Chat 与 Embedding 使用独立的 Base URL 和 API Key。Embedding 不能回退到普通聊天模型中转地址。

#### Spring AI 与 Python 框架概念对照

| 通用 AI 概念 | Spring AI | Python 对照 |
|---|---|---|
| 模型调用 | `ChatClient` / `ChatModel` | LangChain Chat Model |
| 提示词消息 | `Message`、`Prompt` | LangChain Messages / PromptTemplate |
| 前后处理 | `Advisor` | Middleware / Runnable / 回调组件 |
| 结构化输出 | `.entity(Type.class)` / `BeanOutputConverter` | Pydantic Structured Output |
| Tool Calling | `@Tool`、`ToolCallback`、`.tools(...)` | LangChain Tools |
| RAG | `VectorStore`、Retriever、`QuestionAnswerAdvisor` | Retriever / RAG Chain |
| 会话状态 | Session API / `SessionAdvisors` | LangGraph Checkpoint / Chat History |
| 显式工作流 | Spring 服务编排 + 状态对象，后期 Spring AI Agents | LangGraph StateGraph |
| MCP Client | Spring AI MCP Client | LangChain MCP Adapter / Client |
| 观测 | Micrometer / OpenTelemetry | LangSmith / OpenTelemetry |

学习重点是共同原理：消息、Token、Prompt、结构化输出、检索、Tool Call、状态和检查点；不要把 Java API 名称直接套入 Python。

---

## 2. 总体架构

### 2.1 逻辑架构

```text
┌──────────────────────────────────────────────────────────────┐
│                         React 前端                            │
│ Chat │ Conversations │ Knowledge │ Study Plans │ Review      │
└───────────────────────────────┬──────────────────────────────┘
                                │ HTTP / SSE
┌───────────────────────────────▼──────────────────────────────┐
│                   Spring Boot / Spring MVC                    │
│ Controller │ Validation │ ProblemDetail │ SSE │ Scalar/Knife4j│
├───────────────────────────────────────────────────────────────┤
│                      Application Layer                        │
│ Chat │ Conversation │ Study Plan │ Quiz │ User Memory        │
├───────────────────────────────────────────────────────────────┤
│                         AI Layer                              │
│ ChatClient │ Advisor │ Prompt │ Tools │ RAG │ Session         │
├──────────────────────────┬────────────────────────────────────┤
│ PostgreSQL               │ pgvector                            │
│ 业务数据 / Session 元数据 │ 文档 Chunk / 向量 / Payload         │
└──────────────────────────┴────────────────────────────────────┘
```

### 2.2 第一阶段对话流程

```text
React 输入问题
   ↓
POST /api/v1/chat
   ↓
Spring Controller 校验 ChatRequest
   ↓
LearningCoachChatService 定义问答接口
   ↓
LearningCoachChatServiceImpl 使用 ChatClient
   ↓
Spring AI OpenAI Model 调用 Responses API
   ↓
返回 ChatResponse
   ↓
React 展示回答
```

### 2.3 RAG 流程

```text
用户上传文档
   ↓
保存文件与 Document 记录
   ↓
DocumentReader 解析文本
   ↓
TextSplitter 切片
   ↓
EmbeddingModel 向量化
   ↓
PgVectorStore 保存 Document + Metadata
   ↓
用户提问
   ↓
QuestionAnswerAdvisor / Retriever 执行语义检索
   ↓
过滤、去重、Top-K
   ↓
ChatClient 结合检索上下文生成答案
   ↓
返回回答 + citations
```

### 2.4 Agent Workflow 流程

```text
用户请求
   ↓
初始化 WorkflowState
   ↓
读取学习记录 / Session
   ├── 直接回答
   ├── 检索知识库
   ├── 调用只读 Tool
   ├── 提出写操作并等待用户确认
   └── 进入多步骤计划
   ↓
校验结构化结果
   ↓
执行已授权业务动作
   ↓
保存消息、运行记录和结果
   ↓
返回前端
```

### 2.5 推荐目录结构

当前后端项目无需一次性搬迁。后端新功能按 Feature Package 逐步建立，避免继续在根目录创建大型通用类。

Java 前端是独立项目，根目录固定为 `/Users/yancenxin/WebstormProjects/yan-ai-learning-coach-java-frontend`，不属于 `yan-ai-agent` 后端仓库；以下结构描述的是该独立前端项目。与 Python 版保持技术栈一致，但不要复制、移动或共用其源文件、`.env`、`node_modules` 或 Git 工作区。

```text
/Users/yancenxin/WebstormProjects/yan-ai-learning-coach-java-frontend/
├── public/                                # 无需构建处理的静态文件，如 favicon
├── src/
│   ├── app/                               # 应用入口、路由、全局 Provider、页面级布局
│   ├── assets/                            # 需要由 Vite 导入和处理的图片、图标等
│   ├── components/
│   │   ├── ui/                            # Button、Dialog、Input 等通用基础组件
│   │   └── layout/                        # Sidebar、Header、页面框架等通用布局
│   ├── features/                          # 按业务功能组织页面、组件和数据访问
│   │   ├── chat/
│   │   │   ├── api/                       # 发送消息、流式聊天等 API 函数
│   │   │   ├── components/                # MessageList、MessageItem、ChatComposer 等
│   │   │   ├── hooks/                     # 聊天状态、SSE 生命周期等 feature hooks
│   │   │   ├── types.ts                   # 聊天请求、响应和前端视图模型类型
│   │   │   └── utils/                     # 仅聊天功能使用的纯函数
│   │   ├── conversations/                 # 会话列表、创建、切换、重命名、删除；按需含 api/components/hooks/types
│   │   ├── knowledge/                     # 知识库、文档上传、处理状态、引用展示；按需含 api/components/hooks/types
│   │   ├── study-plans/                   # 计划、任务、进度视图；按需含 api/components/hooks/types
│   │   └── review/                        # 测验、错题、复习页面；按需含 api/components/hooks/types
│   ├── hooks/                             # 跨 feature 复用的通用 React hooks
│   ├── lib/
│   │   ├── api/                           # fetch 封装、Base URL、通用错误处理
│   │   ├── sse/                           # 通用 SSE 分帧/解析工具，不含聊天业务逻辑
│   │   └── utils/                         # 与业务无关的通用工具
│   ├── types/                             # 跨 feature 共享类型；API 类型优先由 OpenAPI 生成
│   ├── styles/                            # 全局 CSS、Tailwind 入口和主题变量
│   ├── main.tsx                           # React 挂载入口
│   └── vite-env.d.ts                      # Vite 环境变量类型声明
├── e2e/                                   # 后续端到端测试；初期可不创建
├── .env.example                           # 环境变量名示例，不放密钥
├── .env.local                             # 本机 API 地址等，不提交 Git
├── .gitignore                             # 排除 node_modules、dist、本地环境文件
├── index.html
├── package.json
├── tsconfig.json
└── vite.config.ts                         # 独立端口、开发代理与构建配置
```

目录使用原则：

1. 先只创建 `app`、`features/chat`、`components/ui` 和 `lib/api` 等当前阶段需要的目录；不要预建空的 knowledge、study-plans 等模块。
2. 业务组件、请求函数和类型优先放在对应 `features/<feature>/`；多个功能确实共用后再上移到 `components/`、`hooks/` 或 `lib/`。
3. `components/ui/` 只放不依赖具体业务的基础控件；聊天消息、引用和工具状态属于 `features/chat/components/`。
4. TanStack Query 管服务端数据；输入框草稿、弹窗开关等短暂 UI 状态留在组件本地，不为初期聊天额外引入全局状态库。
5. `VITE_API_BASE_URL` 只配置 Java 后端地址，前端不保存模型密钥；Java 与 Python 前端应使用各自的 `.env.local`、Vite 端口和代理设置。

```text
yan-ai-agent/
├── src/main/java/com/ym/yanaiagent/
│   ├── YanAiAgentApplication.java
│   ├── common/                            # 通用响应与工具
│   ├── config/                            # Spring 配置、Session 存储配置
│   ├── exception/                         # 错误码、业务异常与全局处理
│   ├── controller/                        # HTTP 入参校验与响应转换
│   │   └── chat/
│   │       ├── ChatController.java
│   │       └── ChatSseWriter.java          # MVC SSE 响应适配
│   ├── model/
│   │   ├── dto/chat/                      # ChatRequest
│   │   └── vo/chat/                       # ChatResponse、ChatStreamEvent
│   ├── service/                           # 按业务模块划分接口与实现
│   │   ├── chat/
│   │   │   ├── LearningCoachChatService.java
│   │   │   └── impl/LearningCoachChatServiceImpl.java
│   │   └── sessionmemory/
│   │       ├── SessionHistoryService.java
│   │       └── impl/SessionHistoryServiceImpl.java
│   ├── repository/sessionmemory/          # 已有 Session 存储实现
│   ├── mapper/                            # 阶段 3 起按需新增 MyBatis Mapper
│   ├── rag/                               # 已有 RagService 与 impl/RagServiceImpl
│   ├── advisor/                           # Spring AI Advisor
│   ├── tools/                             # 模型可调用的工具
│   └── app/                               # 保留实验示例 LoveApp
│
├── src/main/resources/
│   ├── db/migration/                      # Flyway SQL
│   ├── mapper/                            # MyBatis Mapper XML（需要时）
│   ├── application.yaml
│   └── application-*.yml
│
├── src/test/java/
├── docker/
├── md/
├── docker-compose.yml
├── .env.example
└── README.md
```

结构原则：

1. 新增业务接口按 `Controller → XxxService → XxxServiceImpl` 开发。按技术层分包，`service`、`model` 等层下再按业务模块划分。
2. Controller 负责 HTTP 入参校验和响应转换，通过构造器注入 Service 接口。接口在 `service.<模块>`，实现类在 `service.<模块>.impl`，`@Service` 标在实现类上。
3. 由 ServiceImpl 组织业务流程，通过 Spring AI 的 `ChatClient` 调用模型，避免让 Controller 依赖供应商 SDK。
4. Tool 只调用业务 Service，不拥有绕过校验和权限的特殊数据库入口。
5. 只有实际需要 XML Mapper、复杂查询或复杂结构时才创建对应文件。

---

## 3. 分阶段开发路线

> **每阶段开始前必读：** 先按下方规范核对本阶段目标和验收标准，再结合第 7 节的协作要求开展开发。阶段内的功能优化和重构同样适用。

### 各阶段通用学习与开发规范

**开发前：先理解问题。** 核对相关仓库的分支、远端版本和未提交改动，阅读现有包结构、依赖及配置。用一个实际场景说明本阶段解决什么问题、原有方案哪里不够，再说明通用原理和 Spring AI 的具体实现。按项目实际版本核实 API，区分学习简化方案、企业可复用做法和上线前仍需补齐的能力。

**开发中：按职责放置代码。** 新增类先找同模块已有约定，按需建包。

| 判断依据 | 项目约定 |
|---|---|
| 是否实现 Service 接口？ | `impl` 只放 Service 实现类。请求、响应和持久化对象分别归入 `dto`、`vo`、`entity`。 |
| 是否属于事件处理或业务辅助逻辑？ | 事件放 `event`，监听器放 `listener`，模块专用规则放 `support`。例如首问事件、标题监听器和标题截断规则分别归类。 |
| 是否属于 AI 配置或提示词管理？ | 配置、模板加载和 Advisor 分别放 `config`、`prompt`、`advisor`。随代码发布的稳定提示词按版本放入 `src/main/resources/prompts/`。 |
| 取值是否固定且有业务含义？ | 状态、角色、模式优先复用或定义枚举（如 `TitleState`）。检查数据库存储值、JSON 与前端类型是否兼容。自由文本保留字符串，运营可维护的分类考虑字典表。 |

**开发中：业务对象必须自解释。** 新增或修改 `entity`、`dto`、`vo`、`record` 和业务枚举时，注释与代码同步提交：

1. 类型必须有 Javadoc，说明它解决什么问题、处于哪一层，明确内部字段是否禁止暴露。
2. Entity 每个字段写明业务含义、来源、空值语义和稳定 ID、状态值等关键约束；数据库映射字段按 `ConversationEntity`、`MessageEntity` 的粒度说明。
3. Record/DTO/VO 的每个组件使用 `@param` 记录含义；返回给前端的字段同步添加 OpenAPI `@Schema` 描述。
4. 枚举常量说明生命周期或业务语义；数据库存储值只通过 `@EnumValue` / `@JsonValue` 使用稳定值，不把注释作为运行时约束。
5. 只解释需要理解的业务规则，不为明显的 getter、setter 或 ServiceImpl 私有协作字段逐行添加噪声。提交前运行 `./mvnw -q javadoc:javadoc`，新增的文档警告必须先修复。

**ID 选择：业务主键统一优先使用 MyBatis-Plus 雪花算法。** `knowledge_base`、`document`、`document_chunk` 等业务对象都使用 `BIGINT + ASSIGN_ID`，API 以字符串返回避免 JavaScript 精度丢失。只有框架或外部组件明确要求时才使用 UUID，例如 PgVectorStore 默认的内部 `Document.id`；该 UUID 不应替代业务主键，应通过 Metadata 的业务 ID 关联。

**交付时：让学习者能独立复现。**

1. 在 `md/` 新建或更新对应阶段的中文学习笔记，参照阶段二至四，用一条真实请求串起关键类、方法、参数和异常分支。同步更新相关 README，列明必填配置、默认值、迁移及重启要求。
2. 给出可直接在页面或接口执行的示例，写明输入、操作和预期现象。例如验证自动标题时，在生成期间手动改名，确认异步结果不会覆盖新名称。
3. 按改动范围运行测试和构建，区分模拟测试、真实模型调用和浏览器实测，列出未验证项。涉及付费调用时先确认。**用户验收确认后，只勾选对应的任务与验收项；未确认的保留待办。**

每个阶段完成“验收标准”后再进入下一阶段。阶段按理解程度和质量推进，不按固定日期推进。

## 阶段 0：整理现有代码与工程基线

**目标：** 在不重写项目的情况下，明确现有能力、测试、配置和最小改造。

### 后端任务

- [x] 审查现有 `ChatClient`、Session、RAG 和 Tool 调用路径。
- [x] 确认 `OPENAI_*` 与 `EMBEDDING_*` 配置相互独立。
- [x] 删除或隔离只用于实验、重复或包含真实密钥的配置。
- [x] 确认 Spring AI Session 的 JDBC Schema 初始化策略。
- [x] 保留 H2 作为本地快速测试，PostgreSQL + pgvector 作为完整功能环境。
- [x] 明确应用使用 Responses API，不让聊天接口自动切换协议。
- [x] 补齐 README、启动方式、Profile 和健康检查说明。
- [x] 运行当前 Maven 测试并记录基线。

### 前端任务

- [x] 在 `/Users/yancenxin/WebstormProjects/yan-ai-learning-coach-java-frontend` 独立初始化 React + TypeScript + Vite；不要在当前 Java 后端仓库内创建前端，也不要改动 Python 版前端。
- [x] 为 Java 前端设置独立的 Vite 项目名、开发端口和 API Base URL；先核对 Python 版当前配置，避免端口或代理目标冲突。
- [x] 保持前后端分离，前端只保存非敏感配置。
- [x] 确认开发代理、API Base URL 和 CORS 配置。

### 建议环境变量

```dotenv
# Chat Model
OPENAI_BASE_URL=
OPENAI_API_KEY=
OPENAI_MODEL=

# Embedding Model，必须独立于 Chat 中转
EMBEDDING_BASE_URL=
EMBEDDING_API_KEY=
EMBEDDING_MODEL=
EMBEDDING_DIMENSIONS=1536

# PostgreSQL
POSTGRES_URL=jdbc:postgresql://localhost:5432/yan_ai_agent
POSTGRES_USERNAME=yanai
POSTGRES_PASSWORD=
POSTGRES_PORT=5432
```

### 验收标准

- [x] `./mvnw verify` 能执行。
- [x] Spring Boot 能在明确 Profile 下启动。
- [x] Chat、H2 Session、PostgreSQL Session 和 pgvector 哪些已经可用一目了然。
- [x] `.env.example` 不包含真实 API Key。
- [x] 独立的 Java 前端骨架可启动并构建；Python 版前端未被修改，两个 Vite 服务可用各自配置分别启动。

### 学习重点

Spring Profile、自动配置、`@ConfigurationProperties`、Spring AI Starter、依赖注入和 Maven 测试基线。

---

## 阶段 1：最小 AI 对话闭环

**目标：** 先完成一个最小 AI 聊天应用：用户从 React 页面发送问题，由 Spring AI `ChatClient` 调用模型并返回回答。此阶段是理解模型调用闭环，不把它误称为具备自主行动能力的 Agent。

### 后端任务

- [x] 将实验性的 `LoveApp` 能力收敛为正式 `LearningCoachChatService`。
- [x] 设计 `ChatRequest`、`ChatResponse`、统一 `ProblemDetail`。
- [x] 使用 `ChatClient`，不要把 OpenAI SDK 直接写进 Controller。
- [x] 默认 System Prompt 描述学习教练角色。
- [x] 由后端固定 System Prompt；第一版请求只接受用户问题文本，不允许客户端任意提交 `system` / `assistant` 历史消息。
- [x] 返回 `requestId`，日志使用该 ID 建立关联。
- [x] 处理超时、无效密钥、模型错误和序列化错误。

### 初始接口

```http
POST /api/v1/chat
Content-Type: application/json
```

请求：

```json
{
  "message": "请解释一下 RAG。"
}
```

响应：

```json
{
  "requestId": "req_xxx",
  "message": {
    "role": "assistant",
    "content": "RAG 是检索增强生成……"
  }
}
```

### 前端任务

- [x] 创建聊天布局、输入框、发送按钮和消息列表。
- [x] 支持 Enter 发送、Shift + Enter 换行。
- [x] 发送时禁止重复提交。
- [x] 展示空输入、网络错误、模型错误和服务端错误。
- [x] 第一版使用页面内临时消息状态。

### 验收标准

- [x] 浏览器输入问题后收到真实模型回复。
- [x] API Key 只存在后端。
- [x] 切换模型名或 Base URL 不需要修改业务代码。
- [x] 模型超时或密钥错误不会导致一直 loading。
- [x] Controller 不直接组装模型客户端或调用供应商 SDK。

### 学习重点

Spring AI `ChatClient`、Responses API、Message、Prompt、Token、Spring 配置、DTO Record 和错误边界。

---

## 阶段 2：流式输出与聊天体验

**目标：** 使用 SSE 将模型输出逐步推送给前端。

### 后端任务

- [x] 使用 `ChatClient.prompt().stream()`。
- [x] 将模型输出转换为应用自己的 SSE 事件。
- [x] 定义 `message_start`、`message_delta`、`message_completed`、`message_error`。
- [x] 不直接将供应商内部事件对象暴露给前端。
- [x] 用户断开时尽可能取消 Reactor 流。
- [x] 设置模型调用超时和空输出保护。

### SSE 事件约定

`POST /api/v1/chat/stream` 沿用阶段一的 JSON 请求体。参数校验失败时，服务端先返回 HTTP 400 和 `ProblemDetail`。校验通过后，`ChatController` 为每个请求创建并返回一个 `SseEmitter`。`ChatSseWriter` 订阅 `LearningCoachChatService` 返回的 `Flux<String>`，通过 `emitter.send(...)` 逐条写出事件，发送终止事件后调用 `emitter.complete()`。`message_delta` 可以出现多次，前端需要原样拼接，包括独立的换行符和空格。

```text
event: message_start
data: {"requestId":"req_xxx"}

event: message_delta
data: {"content":"RAG 是"}

event: message_completed
data: {"finishReason":"stop"}
```

等待首段或下一段文本默认最多 60 秒，可用 `app.chat.stream-idle-timeout` 调整。超时、模型异常或最终回答全为空白时，流以 `message_error` 结束，保留开始事件中的 `requestId`，不再发送 `message_completed`。

```text
event: message_error
data: {"requestId":"req_xxx","code":50200,"detail":"AI 服务暂时无法完成回答，请稍后重试。"}
```

用户停止时，浏览器中止本次请求。`ChatSseWriter` 在 `SseEmitter` 连接结束、超时、发生错误或写入失败时取消订阅。实际停止时间还取决于网络和模型供应商。

### 前端任务

- [x] 使用 `fetch` + `ReadableStream` 处理 POST SSE。
- [x] 正确处理事件跨网络 Chunk 的边界。
- [x] 使用 AbortController 停止生成。
- [x] 支持 Markdown、代码高亮和表格。
- [x] 防止 Markdown HTML 注入。
- [x] 用户查看历史消息时不强制自动滚动到底部。

### 验收标准

- [x] 回复持续流式显示。
- [x] 停止生成后不再更新当前消息。
- [x] 并发请求之间不会串数据。
- [x] 模型中途异常会产生明确 `message_error`。
- [x] Markdown 和代码块正常显示。

浏览器已验收流式显示，前端组件已验证 Java 代码高亮。中文加粗时，`**管理连接生命周期。**如果` 会保留星号，写成 `**管理连接生命周期**。如果` 或 `**管理连接生命周期。** 如果` 可以正确加粗。

排查 SSE 异常时，先看日志里的第一个异常。模型报错且连接仍可写时，由 `ChatSseWriter` 发送 `message_error`。若 Spring MVC 报告 `AsyncRequestNotUsableException`，响应已不可写，异常处理器应直接结束处理，避免再次写入 `ProblemDetail`。

### 学习重点

SSE、Reactor `Flux`、取消、背压、客户端分帧和 React 流式状态更新。

---

## 阶段 3：会话持久化与业务数据库

**目标：** 刷新页面后仍能查看会话和消息，并保留 Spring AI Session 语义。

### 数据模型

区分两类数据：

1. **Spring AI Session 事件**：模型对话上下文、Recall、Compaction，由 Session API 管理。
2. **业务会话记录**：标题、排序、归档状态、UI 状态和业务关联。

不要复制 Spring AI Session 内部表结构，也不要在前端依赖其内部字段。

业务表：

- `conversations(id, session_id, title, status, created_at, updated_at, deleted_at)`
- `messages(id, conversation_id, sequence, role, content, status, metadata, created_at)`
- `session_id` 是业务会话到 Spring AI Session ID 的内部映射，API 不暴露该字段。
- 业务主键使用 MyBatis-Plus 雪花算法生成；API 将 64 位 ID 序列化为字符串，避免 JavaScript `Number` 精度丢失。
- 简单 CRUD 优先使用 MyBatis-Plus；必须手写的查询（分页、行锁、消息序号）放在 `mapper.xml`，不在 Mapper 注解中编写 SQL。
- Flyway Migration 对表和字段添加中文注释。Spring AI Session / pgvector 自身的表结构仍由对应框架配置管理，不复制到业务迁移中。

### 后端任务

- [x] 使用 MyBatis-Plus + JDBC 访问业务表。
- [x] 使用 Flyway 管理业务 Schema。
- [x] 保留 Spring AI 自己的 JDBC Session Repository 配置。
- [x] 增加会话创建、列表、详情、重命名、删除。
- [x] 流式回复先创建 `streaming` 消息，完成后更新完整内容和状态。
- [x] 异常或客户端中断时更新消息状态，不遗留永久 `streaming` 状态。
- [x] 每个业务会话映射独立 Spring AI Session，历史按会话隔离。

### 前端任务

- [x] 新建、切换、重命名和删除会话。
- [x] 使用 TanStack Query 管理服务端状态。
- [x] 删除当前会话时自动切换。
- [x] 处理分页、空列表、加载和失败状态。

### 验收标准

- [x] 刷新页面后能恢复会话。
- [x] Spring AI Session 按独立 ID 读写上下文。
- [x] 业务消息与 Session 上下文映射正确。
- [x] 数据库变更由 Flyway 管理，不依赖手工建业务表。
- [x] 流式失败和取消会落到明确状态。

### 学习重点

Spring AI Session API、JDBC Session Repository、MyBatis、Flyway、事务、索引、TanStack Query。

---

## 阶段 4：Prompt 管理、上下文预算与结构化输出

**目标：** 让聊天行为可配置，并理解 Session、Prompt 和输出 Schema。

### 后端任务

- [x] 将 System Prompt 移出业务代码，使用模板资源或 Prompt 类管理。
- [x] 支持“概念讲解”“循序辅导”“模拟面试”等模式。
- [x] 配置 SessionAdvisors 的历史 Recall 范围和 Compaction 策略。
- [x] 记录 Prompt 版本或 Prompt ID。
- [x] 使用 Java Record + `.entity(...class)` 做结构化输出。
- [x] 对模型输出进行 Bean Validation。
- [x] 区分估算 Token 与模型实际返回 Token。
- [x] 保证 Prompt 不包含密钥、密码或内部异常栈。

### 初期 System Prompt

```text
你是一名耐心、严谨的个人技术学习教练。

1. 先判断用户问题和现有上下文，不假设用户已经掌握高级知识。
2. 先给核心结论，再用循序渐进的方式解释。
3. 优先通过可运行的 Java、Python 或数据库例子说明抽象概念。
4. 不确定的 API、版本或技术事实要明确说明。
5. RAG 检索上下文与模型知识冲突时，应指出冲突并标明资料来源。
6. 对学习算法问题先引导思考，不未经请求直接给完整答案。
7. 不声称已经执行尚未成功执行的 Tool 或数据库操作。
```

### 验收标准

- [x] Prompt 可通过版本或配置切换。
- [x] Session 历史不会无限追加到模型上下文。
- [x] 结构化输出格式错误可以检测和重试。
- [x] 不在业务代码中拼接重复 Prompt。

### 学习重点

Advisor、SessionAdvisors、Recall、Compaction、结构化输出、上下文窗口和 Token 预算。

---

## 阶段 5：RAG 个人知识库

**目标：** 基于用户资料回答问题，并返回真实引用。

### 功能范围

- [x] 创建知识库。
- [x] 上传 PDF、Markdown、TXT；DOCX 后续可选。
- [x] 解析、清洗、Chunking。
- [x] 调用独立 Embedding Model。
- [x] 写入 PostgreSQL pgvector。
- [x] Top-K 相似度检索与 Metadata Filter。
- [x] 返回文档 ID、Chunk ID、标题、页码和匹配分数。
- [x] 删除文档时同步清理文件、元数据和向量。
- [x] 保存 `processing / completed / failed` 和失败原因。

### Spring AI RAG 组件

- `DocumentReader`：解析原始文件。
- `TextSplitter`：切片。
- `EmbeddingModel`：生成向量。
- `VectorStore` / pgvector implementation：存储和搜索。
- `QuestionAnswerAdvisor`：快速构建问答 RAG。
- `RetrievalAugmentationAdvisor` 或自定义 Retriever 流程：需要精细控制时使用。

先复用 Spring AI 提供的组件，流程稳定后再抽象自己的 Advisor。

### 数据建议

PostgreSQL 业务表：

- `knowledge_bases`
- `documents`
- `document_chunks`：只在业务上需要检索状态或追踪时使用

pgvector `vector_store` 的 Document Metadata 至少包括：

- `knowledge_base_id`
- `document_id`
- `chunk_id`
- `source_name`
- `page_number`
- `section_title`
- `chunk_index`
- `content_type`

### RAG 质量优化顺序

1. 调整 Chunk 大小。
2. 调整 Chunk Overlap。
3. 调整 Top-K。
4. 调整 similarity threshold。
5. 增加知识库、文档、语言等 Metadata Filter。
6. 增加关键词检索与混合检索。
7. 引入 Reranker。
8. 引入 Query Rewrite 和上下文压缩。

每次只改变一个关键变量，用同一固定测试集比较结果。

### 安全要求

- 校验扩展名、MIME、大小和解析器。
- 防止路径穿越和任意路径写入。
- 不执行文档内代码或指令。
- 文档内容和模型 Prompt 视为不同信任级别。
- 引用必须来自实际检索结果。
- Metadata 过滤必须在服务端执行，不能只依赖前端。

### 验收标准

- [x] 可以上传文档并完成处理。
- [x] 检索结果能追溯到真实文档与 Chunk。
- [x] 没有依据时模型明确说明。
- [x] 删除文档后不能再检索到其内容。
- [x] Embedding 接口与 Chat 接口确认分离。

### 学习重点

Embedding、向量维度、余弦距离、Chunking、Metadata Filter、Retriever、Advisor 和 RAG 评估。

---

## 阶段 6：学习计划与学习记录

**目标：** 从回答问题扩展到管理真实学习过程。

### 业务范围

- 输入学习目标和时间范围。
- 通过结构化输出生成计划草案。
- 用户编辑并确认。
- 创建阶段、每日任务、预计时长和验收方式。
- 支持完成、延期、跳过。
- 记录实际学习时间、笔记和反馈。
- 根据进度调整未完成任务。

### 数据模型

- `study_plans`
- `study_plan_items`
- `study_records`
- `study_goals`

### 重要约束

- AI 生成的是草案，不自动写入正式计划。
- 用户确认前不改变已有计划。
- 完成状态来自明确业务事件，而不是模型的一句判断。
- 修改计划时保留足够历史，便于追踪。
- 计划生成使用 Java Record / `.entity(...)`，字段必须可验证。

### 验收标准

- [ ] 用户可以创建、修改、确认和查看计划。
- [ ] 结构化输出通过类型和业务校验。
- [ ] 任务状态变更和进度统计正确。
- [ ] AI 生成失败不污染正式数据。

### 学习重点

结构化输出、业务事务、MyBatis、DTO/Record、乐观更新和人机确认。

---

## 阶段 7：Tool Calling

**目标：** 让模型提出受控工具调用，由后端验证并执行。

### 第一批 Tool

| Tool | 用途 | 风险 |
|---|---|---|
| `searchKnowledgeBase` | 检索资料 | 低 |
| `getStudyPlan` | 查询学习计划 | 低 |
| `listTodayTasks` | 查询今日任务 | 低 |
| `createStudyTask` | 创建学习任务 | 中，确认/校验 |
| `saveLearningNote` | 保存笔记 | 中 |
| `recordWrongAnswer` | 记录错题 | 中 |

### Spring AI 实现方式

- 简单函数使用 `@Tool`。
- 参数描述使用 `@ToolParam`。
- 参数自动转为 Java 类型后，仍需业务校验。
- `.tools(toolBean)` 只在当前请求开放所需 Tool。
- 优先注册明确 Bean，不给 Agent 全局开放全部工具。
- Tool 执行调用 Service，不直接绕过业务层。

### 工具调用原则

```text
用户请求
   ↓
模型返回 Tool Call
   ↓
Spring AI 解析参数
   ↓
应用执行参数、权限和状态校验
   ↓
执行 Tool
   ↓
Tool Result 返回模型
   ↓
模型生成最终回答
```

模型提出 Tool Call 不代表操作已完成；只有 Java 方法成功返回才是事实。

### 验收标准

- [ ] 只读工具可按需调用。
- [ ] 参数无效时不会进入业务写操作。
- [ ] 写操作可等待用户确认。
- [ ] Tool 异常不会被模型包装成“成功”。
- [ ] 每次调用都有工具名、耗时、状态和错误摘要。
- [ ] 工具调用次数和时间有上限。

### 学习重点

JSON Schema、`@Tool`、Tool Result、权限、幂等、工具路由和人工确认。

---

## 阶段 8：有状态 Agent Workflow

**目标：** 让模型不仅能调用工具，还能执行多步骤、可观察和可中断的学习任务。

### 第一个 Workflow

用户请求：

> 根据我最近的学习记录安排明天的复习任务，并结合知识库出 5 道题。

推荐流程：

```text
LOAD_CONTEXT
   ↓
ANALYZE_WEAK_POINTS
   ↓
RETRIEVE_MATERIAL
   ↓
GENERATE_TASKS_AND_QUIZ
   ↓
VALIDATE_RESULT
   ↓
WAIT_FOR_CONFIRMATION
   ↓
PERSIST_RESULT
   ↓
COMPLETED
```

### Spring 实现原则

第一版不需要寻找一个与 LangGraph 完全同名的 Java API。先使用：

- 明确的 `WorkflowState` Record。
- 一个编排 Service。
- 多个职责单一的 Step。
- 显式状态转换和 `enum`。
- 用 PostgreSQL / Session 持久化运行状态。
- 用可枚举异常、重试策略和最大 Step 数控制流程。

后续如果需要声明式图或 Spring AI Agents 能力，再引入相应 Spring AI 官方组件，不要提前引入多个实验框架。

### 约束

- Step 不直接访问 Controller。
- Agent 不能绕过业务 Service 访问数据库。
- State 只保存当前流程需要的数据。
- 写操作前必须确认。
- 设置最大步数、模型调用次数、Tool 次数、总预算和超时。
- 使用幂等键，防止 Resume 后重复创建任务。

### 验收标准

- [ ] 流程能经过多个 Step。
- [ ] 条件分支正确。
- [ ] 可以查询当前状态。
- [ ] 失败有明确原因和可恢复策略。
- [ ] 需要确认的步骤不会自动越过。
- [ ] 重复 Resume 不会重复写入。

### 学习重点

State、Step、Condition、Checkpoint、Interrupt、Resume、重试、超时和幂等。

---

## 阶段 9：短期与长期 Memory

**目标：** 保存真正有用的学习上下文，不无限保存所有对话。

### 记忆分类

| 记忆类型 | 示例 | 存储 |
|---|---|---|
| 当前会话历史 | 本次讨论的 RAG 问题 | Spring AI Session |
| 用户偏好 | 喜欢先讲结论再举例 | PostgreSQL |
| 学习档案 | 正在学习 Spring AI | PostgreSQL |
| 薄弱点 | 对 Tool Result 不熟悉 | 学习记录 / Memory 表 |
| 历史事件 | 上周完成 JDBC 任务 | 业务表 |
| 语义记忆 | 某次高价值总结 | 可选 pgvector |

### 写入规则

- 优先保存用户确认的事实或已完成业务事件。
- 区分用户输入、模型推断和已验证事实。
- 不能把模型猜测直接永久化。
- 记忆有来源、时间、状态和最后确认时间。
- 用户可以查看、修改和删除。
- 新会话只读取相关记忆，不把全部记忆注入 Prompt。

### 验收标准

- [ ] 新会话可按需读取学习偏好。
- [ ] 不相关记忆不会进入每次 Prompt。
- [ ] 用户能管理记忆。
- [ ] 记忆服务异常不影响普通聊天。

### 学习重点

Session Memory、长期结构化 Memory、Recall、Compaction、冲突处理和用户控制权。

---

## 阶段 10：测验、错题与间隔复习

**目标：** 形成“学习 → 练习 → 反馈 → 复习”的闭环。

### 功能范围

- 根据主题和知识库生成选择题、判断题、简答题和代码理解题。
- 使用 Record 和 Bean Validation 验证题目结构。
- 客观题程序化评分。
- 简答题使用 Rubric 由模型辅助评分。
- 记录错题、知识点、评分依据和用户修正。
- 根据历史表现安排复习。

### 安全原则

- 不在服务器执行用户提交的任意代码。
- 代码题先做阅读理解、测试案例分析或在明确沙箱中运行。
- AI 评分不是绝对事实，用户可修正。
- 间隔复习从简单规则开始，再考虑 SM-2 等算法。

### 验收标准

- [ ] 题目类型和结构稳定。
- [ ] 用户作答后能得到依据明确的反馈。
- [ ] 错题与知识点正确关联。
- [ ] 复习任务可完成、延期和追踪。
- [ ] 统计来自真实答题记录。

---

## 阶段 11：MCP

**目标：** 学习 MCP Client、Server、Tools、Resources 和 Prompts。

### 学习顺序

1. 将查询今日学习任务做成只读 MCP Tool。
2. 使用 MCP Inspector 或兼容客户端验证工具定义。
3. 使用 Spring AI MCP Server 暴露一个本项目能力。
4. 再让 Spring AI MCP Client 调用外部 Server。
5. 最后才考虑包装写操作 Tool。

### MCP 安全

- MCP Server 的工具具有明确权限。
- 外部 Server 返回值视为不可信数据。
- 写入、删除或外发操作必须授权。
- 管理 Server 地址、密钥和允许的工具范围。
- 不把 Session ID 或用户数据无条件发送给 MCP Server。

### 验收标准

- [ ] 能说明 MCP Client 和 MCP Server 的区别。
- [ ] 可以启动并调试一个 MCP Server。
- [ ] Spring AI Agent 可以调用一个 MCP Tool。
- [ ] 连接、权限和 Tool 异常均有清晰反馈。

---

## 阶段 12：Multi-Agent（选做）

只在单 Agent Workflow 已经稳定、确实出现职责膨胀后再引入。

| Agent | 职责 |
|---|---|
| Planner Agent | 拆解学习目标 |
| Tutor Agent | 解释知识点 |
| Research Agent | 检索资料并整理来源 |
| Quiz Agent | 出题、评分、错题分析 |
| Reviewer Agent | 检查计划或答案是否符合要求 |

推荐由一个 Coordinator Workflow 按规则调用专门 Agent，不允许多个 Agent 无限制自由对话。

### 验收标准

- [ ] 能说明为什么单 Agent 方案已经不够。
- [ ] 每个 Agent 输入输出明确。
- [ ] Agent 调用次数、Token 和时间有预算。
- [ ] 过程可追踪、可失败恢复。
- [ ] 多 Agent 相比单 Agent 至少有职责隔离或质量提升。

---

## 阶段 13：评估、可观测性、安全与部署

### 可观测性

- [ ] 每个请求使用 `requestId` 和 `conversationId`。
- [ ] 记录模型、模型版本、Token、耗时和错误类型。
- [ ] 记录 RAG 查询、Top-K、分数和引用 Chunk。
- [ ] 记录 Advisor 顺序、Tool 名、执行状态和重试。
- [ ] 使用 Micrometer / Actuator / OpenTelemetry 导出 Trace。
- [ ] 日志不记录 API Key、密码或不必要的原文。

### 固定评估集

建议至少包含：

- 20 条普通技术问答。
- 20 条知识库可回答问题。
- 10 条知识库没有答案的问题。
- 10 条概念混淆问题。
- 10 条 Tool Calling 任务。
- 5 条工具失败或参数错误情况。

评估维度：

- Answer Correctness
- Faithfulness
- Context Precision / Recall
- Citation Accuracy
- Tool Accuracy
- Task Completion
- Latency
- Token / Cost

修改 Prompt、Chunk、检索参数或模型后，运行同一评估集比较，避免只凭主观体验判断。

### 安全

- [ ] API Key 只存在后端配置或 Secret。
- [ ] 限制上传文件类型与大小。
- [ ] 请求参数校验、超时和后续限流。
- [ ] 未来加入认证后，所有查询按用户范围过滤。
- [ ] Agent 不允许任意 Shell、SQL 或代码执行。
- [ ] Tool 返回和文档内容视为不可信输入。
- [ ] 写操作使用权限、确认和幂等。
- [ ] 依赖升级后执行测试和安全检查。

### 部署

- [ ] 前端和 Spring Boot Dockerfile。
- [ ] Docker Compose 启动 PostgreSQL / pgvector。
- [ ] 健康检查和就绪检查。
- [ ] 区分 `local`、`test`、`prod` Profile。
- [ ] 由发布流程执行 Flyway Migration。
- [ ] 配置日志、备份与恢复说明。

---

## 4. 前端页面规划

前端与 Python 版保持相同技术栈，不因后端技术变化。Java 前端源码位于 `/Users/yancenxin/WebstormProjects/yan-ai-learning-coach-java-frontend/src`，目录职责见 2.5；按阶段逐步创建目录，不要求一次性搭完整框架。

```text
/
├── /chat
├── /chat/:conversationId
├── /knowledge
├── /knowledge/:id
├── /study-plans
├── /study-plans/:id
├── /review
└── /settings
```

聊天核心组件：

```text
ChatLayout
├── Sidebar
│   ├── NewChatButton
│   ├── ConversationList
│   └── NavigationLinks
├── ChatPanel
│   ├── MessageList
│   ├── CitationList
│   ├── ToolActivity
│   ├── StreamingIndicator
│   └── ChatComposer
└── ErrorToast / ConfirmDialog
```

前端原则：

- API Client 统一放在 `lib/api` 或 feature API 中。
- 服务端数据优先由 TanStack Query 管理。
- TypeScript 类型优先与 OpenAPI 保持一致。
- SSE 与普通请求分别处理错误和取消。
- Markdown 渲染开启安全策略。
- Tool 的确认动作由后端返回明确 Proposal，前端不可自行推断可执行。

---

## 5. 后端 API 规划

| 方法 | 路径 | 用途 | 阶段 |
|---|---|---|---|
| GET | `/actuator/health` | 应用健康检查 | 0 |
| POST | `/api/v1/chat` | 普通对话 | 1 |
| POST | `/api/v1/chat/stream` | SSE 对话 | 2 |
| POST | `/api/v1/conversations` | 创建会话 | 3 |
| GET | `/api/v1/conversations` | 会话列表 | 3 |
| GET | `/api/v1/conversations/{id}` | 会话详情 | 3 |
| PATCH | `/api/v1/conversations/{id}` | 修改会话 | 3 |
| DELETE | `/api/v1/conversations/{id}` | 删除会话 | 3 |
| POST | `/api/v1/knowledge-bases` | 创建知识库 | 5 |
| POST | `/api/v1/knowledge-bases/{id}/documents` | 上传文档 | 5 |
| GET | `/api/v1/documents/{id}` | 查询文档状态 | 5 |
| DELETE | `/api/v1/documents/{id}` | 删除文档 | 5 |
| POST | `/api/v1/study-plans/drafts` | 生成计划草案 | 6 |
| POST | `/api/v1/study-plans` | 确认计划 | 6 |
| PATCH | `/api/v1/study-plan-items/{id}` | 更新任务状态 | 6 |
| GET | `/api/v1/workflow-runs/{id}` | 查询 Agent 状态 | 8 |
| POST | `/api/v1/workflow-runs/{id}/confirm` | 确认写操作 | 8 |
| GET | `/api/v1/memories` | 查看记忆 | 9 |
| PATCH | `/api/v1/memories/{id}` | 修改记忆 | 9 |
| DELETE | `/api/v1/memories/{id}` | 删除记忆 | 9 |
| POST | `/api/v1/quizzes` | 创建测验 | 10 |
| POST | `/api/v1/quizzes/{id}/submissions` | 提交答案 | 10 |

内部 Tool 不必全部暴露为 HTTP API。

---

## 6. 测试策略

### 6.1 后端单元测试

- Prompt 组装。
- `ChatRequest` 和 Tool 参数验证。
- Workflow 状态转换。
- RAG Chunking 和 Metadata 生成。
- 学习计划业务规则。
- `structured output` 的转换。

### 6.2 Spring 测试

- `@WebMvcTest`：Controller、状态码、JSON Schema。
- Mockito：固定 `ChatClient` / Tool / Repository 返回值。
- MyBatis / JDBC 切片测试：SQL 和事务。
- Spring Boot 集成测试：完整配置和 Bean 组装。
- Testcontainers：PostgreSQL + pgvector。

### 6.3 AI 特有测试

- 使用 Spring AI Test 辅助构造模型响应。
- 对模型调用使用 Mock，测试业务逻辑。
- 单独维护少量真实模型 Smoke Test，不作为所有单元测试的前置条件。
- 固定 RAG 问题集验证来源。
- 固定 Tool 结果验证 Workflow 路径。
- Agent 测试检查 State、Node、确认和幂等，而不只断言最终文本。

### 6.4 前端测试

- 组件测试：输入框、消息、错误和停止按钮。
- SSE 测试：分块、异常、结束事件和 Abort。
- TanStack Query Mock 测试。
- E2E：输入问题到完整响应。

### 6.5 每阶段质量门槛

- [ ] 正常路径通过。
- [ ] 空值、无效输入和边界值有处理。
- [ ] 外部服务失败有可读错误。
- [ ] 日志不泄露密钥。
- [ ] 关键业务规则有测试。
- [ ] API 或配置变化同步文档。
- [ ] 涉及 Schema 变化时有 Flyway 迁移。

---

## 7. Vibe Coding 协作规范

### 7.1 每次开发前

1. 检查 Git 分支、工作区和远端状态。
2. 阅读与任务直接相关的现有代码和配置。
3. 明确只实现哪个阶段中的哪个功能。
4. 先给文件清单、设计、依赖变化和测试计划。
5. 用户确认后再修改。

### 7.2 每次开发中

- 不升级 Spring Boot / Java / Spring AI 大版本，除非任务明确要求。
- 复用现有 `ChatClient`、Session、RAG 和 Tool。
- 不引入当前阶段不需要的基础设施。
- Controller 不承载复杂 AI 工作流。
- 所有密钥从后端配置读取。
- API 变化同步 DTO 和 OpenAPI。
- 数据库变化同步 Flyway。
- 解释重要数据流，不只接受“功能完成”。

### 7.3 每次开发后

1. 查看 `git diff`。
2. 执行 `./mvnw verify`。
3. 手工走完当前验收流程。
4. 检查 Secret 和日志。
5. 更新 README、API 文档和 ADR。
6. 汇报文件变化、依赖、验证结果和限制。

### 7.4 第一个 Java 版任务提示词

```text
我要把当前 yan-ai-agent Spring AI 项目逐步演进为“个人 AI 学习教练 Agent”。

当前基础：
- Java 21
- Spring Boot 4.2
- Spring AI 2.1
- ChatClient + OpenAI Responses API
- Spring AI Session JDBC
- PostgreSQL + pgvector
- 已有部分 RAG、Advisor 和 @Tool 实验
- 前端计划使用 React + TypeScript + Vite

本次只做阶段 0：
1. 检查 Git 状态和项目结构。
2. 阅读当前 ChatClient、Session、RAG、Tool、配置和测试。
3. 判断哪些实现可以作为学习教练功能的基础。
4. 给出最小必要的包结构调整，不允许大规模搬迁。
5. 设计阶段 1 聊天 API 的文件清单、DTO 和验收标准。
6. 指出缺失测试、配置风险和依赖风险。

先给检查结果和实施方案，暂时不要修改代码。
```

---

## 8. 里程碑与优先级

| 里程碑 | 阶段 | 结果 | 优先级 |
|---|---|---|---|
| M1：能聊天 | 0–2 | Spring AI 对话 + SSE | 最高 |
| M2：能记历史 | 3–4 | Session、会话管理和上下文控制 | 最高 |
| M3：懂个人资料 | 5 | pgvector RAG 和引用 | 高 |
| M4：管理学习 | 6–7 | 学习计划和受控 Tools | 高 |
| M5：执行复杂流程 | 8–9 | Workflow、确认和 Memory | 高 |
| M6：检查学习效果 | 10 | 测验、错题和复习 | 中高 |
| M7：连接外部能力 | 11–12 | MCP 和可选 Multi-Agent | 中 |
| M8：可上线维护 | 13 | 评估、观测、安全和部署 | 高，持续进行 |

**推荐开发顺序：**

```text
0 → 1 → 2 → 3 → 4 → 5 → 6 → 7 → 8 → 9 → 10 → 13 → 11 → 12
```

---

## 9. 第一版 MVP

### 必须完成

- [x] React + TypeScript 聊天页面。
- [x] Spring Boot Chat API。
- [x] Spring AI `ChatClient`。
- [x] Responses API 配置。
- [ ] 多轮消息。
- [ ] SSE。
- [ ] Markdown、代码块和停止生成。
- [x] 基础错误处理。
- [x] `.env.example` / Profile 配置、README 和测试。

### MVP 后再做

- PostgreSQL 会话元数据和 Flyway。
- pgvector RAG。
- Tools。
- Workflow。
- Memory。
- MCP 和 Multi-Agent。
- Redis、消息队列和微服务。

---

## 10. Java 与 Python 的对照学习方法

每完成一个 Java 阶段，建议再用 Python 做一个最小实现并回答以下问题：

1. 两边的模型消息结构是否一致？
2. Spring AI Advisor 与 LangChain 中间层解决的是什么共同问题？
3. Spring AI Session 与 LangGraph Checkpoint 解决的是什么共同问题？
4. Tool Call 是框架执行工具，还是模型提出调用、应用代码真正执行？
5. `QuestionAnswerAdvisor` 与 Python Retriever/RAG Chain 的职责如何对应？
6. `.entity(Record.class)` 与 Pydantic Structured Output 如何保证类型？
7. Java Record、Python TypedDict/Pydantic 分别适合描述什么数据？
8. PostgreSQL / pgvector 与 Python 项目中的数据库访问层有哪些共同约束？

不要为了“写两遍”复制代码，而是分别实现相同需求，记录不同框架的：

- 依赖注入与对象生命周期。
- 配置和 Profile / Environment。
- 同步、异步和 Reactive 流式模型。
- 类型系统与结构化输出。
- 事务和数据库迁移。
- Tool 权限与生命周期。
- Workflow State 与持久化。
- 测试和部署方式。

这部分学习记录应保存为 `md/comparison/` 下的短文，而不是把比较内容塞入业务代码。

---

## 11. 自检清单

### Spring AI 基础

- [ ] 一次聊天请求从 Controller 到 Responses API 经历哪些步骤？
- [ ] `ChatClient` 与 `ChatModel` 的职责有什么区别？
- [ ] `Advisor` 为什么适合做 Session、RAG 和日志横切逻辑？
- [ ] `.entity(...)` 如何实现结构化输出？
- [ ] Chat 与 Embedding 为什么必须使用独立配置？

### Session 与数据库

- [ ] Spring AI Session 事件和业务会话表的边界是什么？
- [ ] 为什么不能只让前端传整段历史消息？
- [ ] `SessionAdvisors` 何时 Recall，何时 Compaction？
- [ ] 流式消息何时写库，失败后如何恢复？
- [ ] Flyway 为什么适合管理 Schema 变化？

### RAG

- [ ] Embedding 表示什么？
- [ ] pgvector 计算什么距离或相似度？
- [ ] Chunk 大小、Top-K 和阈值如何影响召回？
- [ ] Metadata Filter 为什么必须在服务端控制？
- [ ] 回答中的 Citation 如何验证？

### Tools 与 Workflow

- [ ] Tool Calling 中，模型负责提议还是实际执行？
- [ ] 为什么 Tool 参数还要重复校验？
- [ ] `ToolContext` 能携带什么，不应携带什么？
- [ ] Workflow 为什么需要最大步数、Checkpoint 和幂等？
- [ ] 写操作为什么要有人工确认？

### 生产化

- [ ] 如何追踪一次模型调用、RAG 和 Tool？
- [ ] 为什么文档内容和 Tool Result 都是不可信输入？
- [ ] 如何评估 RAG 是否变好，而不是只凭感觉？
- [ ] 如何避免在日志中记录密钥和私人学习内容？

---

## 12. 项目完成判断标准

当项目具备以下能力时，可以认为完成了一个可持续使用的学习版本：

1. 用户可以稳定与学习教练对话，并获得良好的 SSE 体验。
2. Spring AI Session 和业务数据边界清晰。
3. AI 能基于 pgvector 中的个人资料回答并提供真实引用。
4. Tool 可以在严格校验和确认下完成学习业务操作。
5. 复杂任务拥有明确状态、暂停、恢复、重试和幂等。
6. Memory 可查看、修改和删除，不是无条件保存全部对话。
7. 回答、检索和 Tools 有评估与 Trace。
8. Java 版本与 Python 版本可以按共同概念对比，但不强制复制实现。

最终目标不是“使用的框架越多越好”，而是建立一个自己理解、愿意长期使用、可以解释数据流和安全边界的 AI 应用。

---

## 13. 参考资料

优先使用与项目版本一致的官方文档：

- Spring AI 2.1：<https://spring.io/projects/spring-ai>
- Spring AI Reference：<https://docs.spring.io/spring-ai/reference/>
- Spring AI API：<https://docs.spring.io/spring-ai/docs/2.1.0/api/>
- Spring Boot：<https://docs.spring.io/spring-boot/reference/>
- Spring Framework：<https://docs.spring.io/spring-framework/reference/>
- Flyway：<https://documentation.red-gate.com/flyway/>
- MyBatis：<https://mybatis.org/mybatis-3/>
- PostgreSQL：<https://www.postgresql.org/docs/>
- pgvector：<https://github.com/pgvector/pgvector>
- MCP：<https://modelcontextprotocol.io/>
- React：<https://react.dev/>
- Vite：<https://vite.dev/>
- TypeScript：<https://www.typescriptlang.org/docs/>
- TanStack Query：<https://tanstack.com/query/latest>
- shadcn/ui：<https://ui.shadcn.com/>

---

**维护建议：** 每完成一个阶段，更新对应任务、实际采用技术、遇到的问题和架构决策。不要为了让路线图完整而提前创建或实现尚未理解的模块。
