# Spring Boot Agent Demo 学习笔记

## 1. 项目概览

这个项目是一个多智能体（Multi-Agent）demo，使用 Spring Boot + Spring AI 构建。核心目标是通过多个 Agent 协同处理不同问题类型，同时保留对话记忆、支持工具调用，并结合检索增强生成（RAG）。

主线代码位于 `src/main/java/com/example/multiagent`，这部分才是当前实际运行的多 Agent demo。项目还包含一个独立的 `agentdemo/` 示例目录，展示简单的 `ChatClient` Bean 配置和 Spring Boot 应用启动，但它不是当前主线多 Agent 逻辑的一部分。

重要依赖：
- Spring Boot `4.0.5`
- Java `21`
- Spring AI `2.0.0`
- `spring-ai-starter-mcp-server-webmvc`
- `spring-ai-starter-model-openai`
- `spring-ai-starter-vector-store-pgvector`

主要模块：
- `src/main/java/com/example/multiagent/agent`：不同 Agent 实现
- `src/main/java/com/example/multiagent/controller`：路由与会话流程
- `src/main/java/com/example/multiagent/memory`：会话记忆管理
- `src/main/java/com/example/multiagent/rag`：知识检索组件
- `src/main/java/com/example/multiagent/tools`：模型可调用工具


## 2. 关键概念对照

### Agent
- `RouterAgent`：路由 Agent，负责判断当前问题应该交给 `order` 还是 `rag` 处理。
  - 文件：`src/main/java/com/example/multiagent/agent/RouterAgent.java`
- `OrderAgent`：订单处理 Agent，负责订单和物流类查询。
  - 文件：`src/main/java/com/example/multiagent/agent/OrderAgent.java`
- `RagAgent`：知识问答 Agent，负责基于知识库回答常见问题。
  - 文件：`src/main/java/com/example/multiagent/agent/RagAgent.java`

### Workflow
工作流程由 `MultiAgentController.chat()` 实现：
1. 接收请求
2. 从 `ConversationMemory` 读取历史
3. 让 `RouterAgent` 做路由决策
4. 调用对应子 Agent 处理
5. 保存用户和助手消息到记忆
6. 返回最终结果

- 文件：`src/main/java/com/example/multiagent/controller/MultiAgentController.java`

### Planning
本项目中的 Planning 是“决策分派流程”：
- `RouterAgent` 分析用户意图
- 决定走 `order` 还是 `rag`
- 每个 Agent 根据自身 system prompt 规划如何回答

### Memory
会话记忆由 `ConversationMemory` 管理：
- 保存每个 session 的消息列表
- `getHistory()` 返回完整历史
- `getSummary()` 返回最近 5 轮对话（即最近 10 条消息）的文本摘要

- 文件：`src/main/java/com/example/multiagent/memory/ConversationMemory.java`

### Tool Use
工具由 `@Tool` 注解注册到 Spring AI：
- `OrderQueryTool`：订单查询工具
- `LogisticsQueryTool`：物流查询工具
- `NotificationTool`：短信通知工具
- `ReturnApplyTool`：退货申请工具

当前 `OrderAgent` 通过 `ChatClient.Builder.defaultTools(...)` 绑定了 `OrderQueryTool` 和 `LogisticsQueryTool`，所以模型可以选择调用这些工具来完成订单或物流查询。

- 文件：
  - `src/main/java/com/example/multiagent/tools/OrderQueryTool.java`
  - `src/main/java/com/example/multiagent/tools/LogisticsQueryTool.java`
  - `src/main/java/com/example/multiagent/tools/NotificationTool.java`
  - `src/main/java/com/example/multiagent/tools/ReturnApplyTool.java`


## 3. 进阶概念

### MCP（Multi-Agent Control/Coordination）
项目中的 MCP 不是单一类，而是整体多 Agent 协同结构：
- `MultiAgentController` 负责统一入口和会话管理
- `RouterAgent` 负责调度
- `OrderAgent` / `RagAgent` 执行具体任务
- `ConversationMemory` 提供跨轮上下文

### Function Calling
- `@Tool` 让模型能够“调用 Java 方法”
- Spring AI 将工具注册到 `ChatClient`，模型生成结构化调用，框架执行后返回结果
- 典型场景是 `OrderAgent` 里通过 `defaultTools` 注册工具

### RAG（Retrieval-Augmented Generation）
- `RagAgent` 先用 `VectorStoreService.search(userInput)` 检索相关知识
- 再把检索结果作为 prompt 提供给模型
- 这就是“检索增强生成”：先检索知识，再生成回答

- 文件：`src/main/java/com/example/multiagent/rag/VectorStoreService.java`

### Embedding
- Embedding 在本工程中由 `VectorStore` 封装实现
- 核心思想是把文本转成向量，再按相似度检索
- 这里的 `VectorStoreService` 使用语义搜索返回最相关文档


## 4. 代码流程简述

### 用户入口
- API：`POST /multi-agent/chat`
- 控制器：`MultiAgentController.chat(...)`
- 响应类型：`text/event-stream`，使用 SSE 流式返回模型内容

### 路由决策
- `RouterAgent.route(userInput, history)`
- 生成 JSON 字符串 `{"agent":"order|rag","reason":"..."}`
- Controller 解析后选择子 Agent

### 子 Agent 处理
- `OrderAgent.handle(...)`：将历史和用户问题传给模型，并允许模型调用订单/物流工具
- `RagAgent.handle(...)`：先检索知识，再让模型回答

### 记忆保存
- Controller 将用户消息和助手消息加入 `ConversationMemory`
- `getSummary()` 将最近历史组织成文本，供路由或响应使用
- 如果模型或路由解析失败，`MultiAgentController` 还会通过文本关键字回退判断 agentType


## 5. 学习建议

1. 先运行项目，分别发送：
   - 订单类问题，例如“我的订单 123456 什么时候签收？”
   - 退货政策类问题，例如“退货政策是什么？”
2. 观察日志：`sessionId`、`agentType`、历史上下文是否正确
3. 尝试修改 `RouterAgent` 的 system prompt，体验不同路由策略
4. 尝试在 `RagAgent` 的 `VectorStoreService` 中增加文档，观察回答是否变化
5. 尝试将 `OrderAgent` 扩展为注册 `NotificationTool` 和 `ReturnApplyTool`，学习更多工具调用场景


## 6. 关键文件索引
- `src/main/java/com/example/multiagent/controller/MultiAgentController.java`
- `src/main/java/com/example/multiagent/agent/RouterAgent.java`
- `src/main/java/com/example/multiagent/agent/OrderAgent.java`
- `src/main/java/com/example/multiagent/agent/RagAgent.java`
- `src/main/java/com/example/multiagent/memory/ConversationMemory.java`
- `src/main/java/com/example/multiagent/rag/VectorStoreService.java`
- `src/main/java/com/example/multiagent/tools/OrderQueryTool.java`
- `src/main/java/com/example/multiagent/tools/LogisticsQueryTool.java`
- `src/main/java/com/example/multiagent/tools/NotificationTool.java`
- `src/main/java/com/example/multiagent/tools/ReturnApplyTool.java`
- `agentdemo/config/AiConfig.java` (辅助示例)
- `agentdemo/AgentDemoApplication.java` (辅助示例)


## 6. 关键文件索引
- `src/main/java/com/example/multiagent/controller/MultiAgentController.java`
- `src/main/java/com/example/multiagent/agent/RouterAgent.java`
- `src/main/java/com/example/multiagent/agent/OrderAgent.java`
- `src/main/java/com/example/multiagent/agent/RagAgent.java`
- `src/main/java/com/example/multiagent/memory/ConversationMemory.java`
- `src/main/java/com/example/multiagent/rag/VectorStoreService.java`
- `src/main/java/com/example/multiagent/tools/OrderQueryTool.java`
- `src/main/java/com/example/multiagent/tools/LogisticsQueryTool.java`
- `src/main/java/com/example/multiagent/tools/NotificationTool.java`
