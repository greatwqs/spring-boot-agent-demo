# Spring Boot Agent Demo

基于 Spring Boot 4.2.0 和 Spring AI 2.1.0 的电商售后示例。应用提供 ReAct 工具调用和多 Agent 路由两个入口，共用模拟订单和物流工具。

## 本地启动

使用 JDK 21 和 Maven，在项目根目录执行以下命令。调用默认配置的智谱模型时，请使用有效的 API 密钥。

```bash
export OPENAI_API_KEY='你的智谱 API 密钥'
mvn spring-boot:run
```

也可以运行 `mvn package`，再执行 `java -jar target/spring-boot-agent-demo-1.0.0.jar`。默认端口为 `8080`。

默认 profile 为 `test`。从项目根目录启动时，可通过本地 `config/application-test.yml` 中的 `spring.ai.openai.api-key` 配置测试密钥。该文件已加入 Git 忽略规则，环境变量 `OPENAI_API_KEY` 优先。

默认使用内存向量库，应用可在没有 PostgreSQL 和模型密钥的情况下启动。调用问答接口需要模型服务可用。首次进入 RAG 分支时，应用调用嵌入模型为内置知识生成向量。

## 接口示例

两个接口都接收纯文本请求体。

| 接口 | 响应 | 用途 |
| --- | --- | --- |
| `POST /agent/react` | 完整文本 | 在有限轮次内调用模型和订单、物流工具 |
| `POST /multi-agent/chat?sessionId=demo` | SSE（`text/event-stream`） | 根据问题和历史路由至订单或知识问答 Agent |

```bash
curl -H 'Content-Type: text/plain; charset=UTF-8' \
  --data '请查询订单 12345 的状态' http://localhost:8080/agent/react

curl -N -H 'Content-Type: text/plain; charset=UTF-8' \
  --data '退货政策是什么？' 'http://localhost:8080/multi-agent/chat?sessionId=demo'
```

多 Agent 接口可用同一个 `sessionId` 继续对话。省略时使用 `default`。

## 模型和向量库配置

| 环境变量 | 默认值 | 用途 |
| --- | --- | --- |
| `OPENAI_API_KEY` | 本地占位值 | 模型服务密钥 |
| `OPENAI_BASE_URL` | `https://open.bigmodel.cn/api/paas/v4` | OpenAI 兼容接口基础地址 |
| `OPENAI_CHAT_MODEL` | `glm-4.6` | 聊天模型 |
| `OPENAI_EMBEDDING_MODEL` | `embedding-3` | 嵌入模型 |
| `EMBEDDING_DIMENSIONS` | `1536` | 嵌入向量维度 |

如需持久化向量，启用 `pgvector` profile。目标 PostgreSQL 实例需支持 pgvector，数据库用户需有初始化所需扩展和向量表的权限。

```bash
export SPRING_PROFILES_ACTIVE=pgvector
export PGVECTOR_PASSWORD='你的数据库密码'
mvn spring-boot:run
```

`PGVECTOR_URL` 默认是 `jdbc:postgresql://localhost:5432/postgres`，`PGVECTOR_USERNAME` 默认是 `postgres`。使用已有向量表时，嵌入模型的输出维度须与表结构一致。会话历史仍保存在应用进程内。

## 项目结构

| 路径 | 职责 |
| --- | --- |
| [src/main/java/com/example/multiagent](src/main/java/com/example/multiagent) | Spring Boot 启动入口、多 Agent 路由、会话记忆、知识检索和共享工具 |
| [src/main/java/com/example/agentdemo](src/main/java/com/example/agentdemo) | ReAct 接口与工具调用循环 |
| [src/main/resources](src/main/resources) | 默认配置与 pgvector profile 配置 |

两个入口的调用顺序、路由与记忆机制见 [AGENT_WORKFLOW_NOTES.md](AGENT_WORKFLOW_NOTES.md)。
