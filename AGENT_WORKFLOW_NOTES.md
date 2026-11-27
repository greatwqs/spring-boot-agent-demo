# Agent 工作流笔记

项目包含两条售后问答流程。两者由同一个 Spring Boot 应用提供，并调用相同的模拟订单和物流工具。启动方式、环境变量和请求示例见 [README.md](README.md)。

## ReAct 工具调用

`POST /agent/react` 由 `ReactController` 接收请求，并将纯文本交给 `ReactService`。

1. 将售后助手提示和用户问题交给聊天模型。请求同时携带订单查询和物流查询的工具定义。
2. 模型返回工具调用时，`ToolCallingManager` 执行工具，并将工具结果与当前消息一起交给下一轮模型调用。
3. 模型返回普通回复时，接口返回完整文本。最多调用模型 10 轮，超过上限时返回提示。

每个 ReAct 请求独立维护本轮消息。实现见 [ReactService.java](src/main/java/com/example/agentdemo/service/ReactService.java)。

## 多 Agent 路由

`POST /multi-agent/chat` 由 `MultiAgentController` 编排，通过 SSE 返回模型内容。

1. 按 `sessionId` 取出最近 10 条消息，将消息角色和文本拼接为历史上下文。
2. `RouterAgent` 根据历史和当前问题生成结构化路由结果，例如 `{"agent":"order","reason":"用户在查询订单"}`。控制器将结果解析为路由记录，解析失败或无法识别路由值时，尝试从原始输出中匹配 `order` 和 `rag`。
3. 将当前用户消息写入会话记忆，再调用对应的子 Agent。
4. 流式发送回答内容，同时累积模型输出。响应流完成时，将累积的助手消息写入会话记忆。子 Agent 返回空流时会重试一次。

会话记忆保存在应用进程内，应用重启后重新开始。最近 10 条消息只限制传给模型的上下文，完整历史仍保存在当前进程。实现见 [MultiAgentController.java](src/main/java/com/example/multiagent/controller/MultiAgentController.java) 和 [ConversationMemory.java](src/main/java/com/example/multiagent/memory/ConversationMemory.java)。

### 订单分支

`OrderAgent` 将问题与历史交给模型，并通过 `ChatClient.Builder.defaultTools(...)` 提供 `query_order` 和 `query_logistics`。Spring AI 执行模型请求的工具调用，并基于工具结果继续生成流式回答。示例订单号包括 `12345` 和 `123456`。短信通知和退货申请工具是代码中的独立示例，当前两个问答流程仅绑定查询工具。实现见 [OrderAgent.java](src/main/java/com/example/multiagent/agent/OrderAgent.java) 和 [tools](src/main/java/com/example/multiagent/tools)。

### RAG 分支

`RagAgent` 先用当前问题检索知识库，再将检索内容、历史和问题交给聊天模型。首次进入分支时，`VectorStoreService` 为内置的退货政策、退款时效和运费说明生成向量。查询时，向量库通过嵌入模型将问题转换为向量，并按相似度检索文档。默认向量库在内存中运行，也可通过 `pgvector` profile 持久化。实现见 [RagAgent.java](src/main/java/com/example/multiagent/agent/RagAgent.java) 和 [VectorStoreService.java](src/main/java/com/example/multiagent/rag/VectorStoreService.java)。

## MCP 与工具调用

MCP 是 Model Context Protocol（模型上下文协议）。项目引入了 Spring AI 的 MCP Server WebMVC starter。上述 HTTP 问答流程使用 Spring AI 的应用内工具调用，多 Agent 分派由应用控制器和路由 Agent 处理。
