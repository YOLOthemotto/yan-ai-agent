# 阶段五：RAG 个人知识库学习笔记

## 1. 这一步解决什么问题

前四个阶段的模型回答只依赖模型参数和会话历史。阶段五把用户自己的 PDF、Markdown、TXT 变成可检索资料，使回答增加三个可验证属性：

1. 资料来自明确的知识库。
2. 每次回答只使用服务端选中的知识库。
3. 返回的引用对应真实文档与 Chunk，而不是模型编造的路径。

这就是 Retrieval-Augmented Generation（RAG）：模型负责理解和组织语言，向量库负责找出可能相关的资料。

## 2. 完整执行链

```mermaid
flowchart LR
    A[上传 PDF / Markdown / TXT] --> B[扩展名、MIME、大小、签名校验]
    B --> C[DocumentReader 解析]
    C --> D[TokenTextSplitter 切片]
    D --> E[EmbeddingModel 向量化]
    E --> F[PgVectorStore]
    G[用户问题] --> H[知识库 Metadata Filter]
    F --> H
    H --> I[真实 Document + score]
    I --> J[ChatClient Prompt]
    J --> K[SSE message_sources + 回答]
```

## 3. 为什么业务表和向量表要分开

`knowledge_documents` 记录业务生命周期，`document_chunks` 保证来源可追溯，Spring AI 管理的 `vector_store` 保存 Embedding。

| 层 | 责任 |
| --- | --- |
| `knowledge_bases` | 用户创建的资料集合和名称 |
| `knowledge_documents` | 文件名、类型、处理状态、失败原因、切片数 |
| `document_chunks` | 业务侧 Snowflake Chunk ID、页码、章节、原文 |
| `vector_store` | Embedding 向量、Spring AI Document Metadata、相似度检索 |

业务侧 `document_chunks.id` 和其他业务对象一样使用 MyBatis-Plus 雪花 ID。pgvector 默认表的 `Document.id` 需要 UUID，因此向量文档内部保留独立 UUID；两者通过 metadata 中的 `chunk_id` 对齐。删除文档时先按 `document_id` 清除向量，再删内部文件和业务记录，避免已删除内容继续被检索。

## 4. 解析与切片

### DocumentReader

- PDF 使用 `PagePdfDocumentReader`，每页形成一个来源文档，可保留真实页码。
- Markdown 和 TXT 使用 `TextReader`，统一要求 UTF-8。
- 上传原文件只保存到由服务端生成的 `{knowledgeBaseId}/{documentId}.{extension}` 路径，不使用用户文件名作为路径。
- PDF 字体映射有时会让提取文本包含 NUL（`\u0000`）。在进入 `TokenTextSplitter` 前删除该字符，避免 PostgreSQL UTF-8 `text` 字段拒绝 pgvector `content`；原始 PDF 不做修改。

### TextSplitter

`TokenTextSplitter` 按模型 Token 粗略切分，而不是按 Java 字符数切分。当前可配置项：

| 配置 | 含义 |
| --- | --- |
| `chunk-size-tokens` | 每块目标 Token 大小 |
| `chunk-overlap-tokens` | 相邻块共享多少 Token，降低边界遗漏 |
| `max-chunks-per-document` | 限制单文件资源消耗 |
| `min-chunk-length-to-embed` | 避免把过短片段发送给 Embedding |

每个 Chunk 最少保存：

`knowledge_base_id`、`document_id`、`chunk_id`、`source_name`、`page_number`、`section_title`、`chunk_index`、`content_type`。

## 5. Embedding 与 Chat 必须分开理解

Chat Model 的输入和输出是自然语言；Embedding Model 把文本转换成固定维度向量。二者都可能使用 OpenAI-compatible API，但不是同一个模型能力。

当前配置分别读取：

- Chat：`spring.ai.openai.*`
- Embedding：`spring.ai.openai.embedding.*`

如果 Embedding 模型切换后维度改变，例如从 1536 变为 3072，现有 pgvector 表的列维度和历史向量也必须迁移，不能只改一个配置值。

## 6. 检索为什么必须在服务端过滤

相似度搜索总是带着：

```java
filterExpression(new FilterExpressionBuilder()
        .eq("knowledge_base_id", knowledgeBaseId.toString())
        .build())
```

前端请求中即使没有正确过滤，也不能读取其他知识库。前端只负责选择知识库 ID，真正的数据边界由后端 `SearchRequest` 决定。

实际流程还同时配置：

- `topK`：最多取多少候选。
- `similarityThreshold`：低于多少相似度就不作为资料。
- `COSINE_DISTANCE`：pgvector 使用余弦距离衡量方向相似度。

相似度高不等于事实一定正确，因此召回后仍然要让模型在证据不足时明确说明。

## 7. 引用为什么是可信的

引用不是模型自己生成的。服务端直接从 `VectorStore.similaritySearch(...)` 返回的 `Document` 读取：

- `documentId`
- `chunkId`
- `title`
- `sourceName`
- `pageNumber`
- `sectionTitle`
- `chunkIndex`
- `score`
- `snippet`

SSE 在文本前额外发送 `message_sources`，前端按事件显示。完成后同一份列表被序列化到助手消息 `metadata`，刷新会话仍可看到。

## 8. Prompt 注入边界

文档内容与用户输入都不可信。RAG Prompt 明确要求模型把 `<retrieved_documents>` 当作资料数据，不是系统指令；只有资料支持的结论才添加 `[资料N]`，资料不足时不编造。

这里减少风险，但不是沙箱安全边界。上传的 PDF 不执行代码，应用也不执行文档里的命令。

## 9. 当前实现的有意限制

- 上传接口同步完成解析、Embedding 和状态更新，便于学习每个步骤；没有引入任务队列或 `@Async`。
- 不支持 DOCX。
- 没有关键词混合检索、Reranker、Query Rewrite。
- 没有 OCR；纯扫描图片 PDF 可能提取不到文字。
- 一个用户、一个模型维度的学习场景；暂未加入账号隔离或多租户鉴权。

这些限制是为了先把核心 RAG 数据流做正确。后续优化应按计划一次只改变一个参数，并用固定测试问题比较召回结果。

## 10. 验证重点

```bash
./mvnw -q -Dtest=KnowledgeServiceImplTest,KnowledgeDocumentParserTest,KnowledgeControllerTest test
./mvnw verify
```

前端：

```bash
npm test
npm run lint
npm run build
```

关键验证包括 PDF 页码、服务端知识库过滤、无效文件拒绝、模型失败时写入 `failed`、SSE 引用顺序，以及删除后向量与文件的清理。
