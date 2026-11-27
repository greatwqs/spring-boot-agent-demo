package com.example.multiagent.controller;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import tools.jackson.databind.json.JsonMapper;

import com.example.multiagent.agent.OrderAgent;
import com.example.multiagent.agent.RagAgent;
import com.example.multiagent.agent.RouterAgent;
import com.example.multiagent.memory.ConversationMemory;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/multi-agent")
public class MultiAgentController {

    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final RouterAgent routerAgent;
    private final OrderAgent orderAgent;
    private final RagAgent ragAgent;
    private final ConversationMemory memory;

    public MultiAgentController(RouterAgent routerAgent,
                                OrderAgent orderAgent,
                                RagAgent ragAgent,
                                ConversationMemory memory) {
        this.routerAgent = routerAgent;
        this.orderAgent = orderAgent;
        this.ragAgent = ragAgent;
        this.memory = memory;
    }

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(@RequestParam(defaultValue = "default") String sessionId,
                             @RequestBody String userInput) {
        log.info("MultiAgentController, chat, sessionId: {}, userInput: {}", sessionId, userInput);

        // 1. 获取历史记忆
        String history = memory.getSummary(sessionId);
        log.info("MultiAgentController, chat, history: {}", history);

        // 2. 路由决策
        String routing = routerAgent.route(userInput, history);
        String agentType = extractAgentType(routing);
        log.info("MultiAgentController, chat, agentType: {}", agentType);

        memory.addMessage(sessionId, new UserMessage(userInput));

        StringBuilder responseAccumulator = new StringBuilder();
        return handleWithRetry(agentType, userInput, history)
                .doOnNext(responseAccumulator::append)
                .doOnError(e -> log.error("MultiAgentController, chat, Agent {} 响应流发生错误", agentType, e))
                .onErrorResume(e -> Flux.just("抱歉，无法处理该问题"))
                .doOnComplete(() -> {
                    String finalResponse = responseAccumulator.toString();
                    memory.addMessage(sessionId, new AssistantMessage(finalResponse));
                    log.info("MultiAgentController, chat, 保存记忆 history: {}", memory.getHistory(sessionId));
                    log.info("MultiAgentController, chat, response: {}", finalResponse);
                });
    }

    private Flux<String> handleWithRetry(String agentType, String userInput, String history) {
        Flux<String> response = handleAgent(agentType, userInput, history);
        return response.switchIfEmpty(Flux.defer(() -> {
                    log.warn("MultiAgentController, handleWithRetry, Agent {} 返回为空，重试一次", agentType);
                    return handleAgent(agentType, userInput, history);
                }))
                .switchIfEmpty(Flux.just("抱歉，无法处理该问题"));
    }

    private Flux<String> handleAgent(String agentType, String userInput, String history) {
        return switch (agentType) {
            case "order" -> orderAgent.handle(userInput, history);
            case "rag" -> ragAgent.handle(userInput, history);
            default -> Flux.just("抱歉，无法处理该问题");
        };
    }

    private String extractAgentType(String routing) {
        try {
            String agent = parseRoutingDecision(routing).agent();
            if ("order".equalsIgnoreCase(agent) || "rag".equalsIgnoreCase(agent)) {
                return agent.toLowerCase();
            }
        } catch (Exception e) {
            log.warn("MultiAgentController, extractAgentType, 路由解析失败，原始输出: {}", routing, e);
        }
        return fallbackAgentType(routing);
    }

    private String fallbackAgentType(String routing) {
        if (routing == null) {
            return "unknown";
        }
        String normalized = routing.toLowerCase();
        if (normalized.contains("order")) {
            return "order";
        }
        if (normalized.contains("rag")) {
            return "rag";
        }
        return "unknown";
    }

    /**
     * 清理并解析可能带有 Markdown 标记的 JSON 字符串
     */
    private RoutingDecision parseRoutingDecision(String rawJson) {
        String cleanJson = rawJson
                .replaceAll("```json\\s*", "")   // 去掉开头的 ```json
                .replaceAll("```\\s*", "")       // 去掉结尾的 ```
                .replaceAll("`", "")             // 去掉单个反引号
                .trim();                         // 去首尾空格

        int start = cleanJson.indexOf('{');
        int end = cleanJson.lastIndexOf('}');
        if (start >= 0 && end > start) {
            cleanJson = cleanJson.substring(start, end + 1);
        }

        return JSON_MAPPER.readValue(cleanJson, RoutingDecision.class);
    }

    /**
     * 路由模型返回的分流结果。
     */
    private record RoutingDecision(String agent, String reason) {
    }
}
