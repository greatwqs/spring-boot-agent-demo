package com.example.multiagent.controller;

import com.example.multiagent.agent.OrderAgent;
import com.example.multiagent.agent.RagAgent;
import com.example.multiagent.agent.RouterAgent;
import com.example.multiagent.memory.ConversationMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@RestController
@RequestMapping("/multi-agent")
public class MultiAgentController {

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
        log.info("sessionId: {}, userInput: {}", sessionId, userInput);

        // 1. 获取历史记忆
        String history = memory.getSummary(sessionId);
        log.info("history: {}", history);

        // 2. 路由决策
        String routing = routerAgent.route(userInput, history);
        String agentType = extractAgentType(routing);
        log.info("agentType: {}", agentType);

        memory.addMessage(sessionId, new UserMessage(userInput));

        StringBuilder responseAccumulator = new StringBuilder();
        return handleWithRetry(agentType, userInput, history)
                .doOnNext(responseAccumulator::append)
                .doOnError(e -> log.error("Agent {} 响应流发生错误", agentType, e))
                .onErrorResume(e -> Flux.just("抱歉，无法处理该问题"))
                .doOnComplete(() -> {
                    String finalResponse = responseAccumulator.toString();
                    memory.addMessage(sessionId, new AssistantMessage(finalResponse));
                    log.info("保存记忆 history: {}", memory.getHistory(sessionId));
                    log.info("response: {}", finalResponse);
                });
    }

    private Flux<String> handleWithRetry(String agentType, String userInput, String history) {
        Flux<String> response = handleAgent(agentType, userInput, history);
        return response.switchIfEmpty(Flux.defer(() -> {
                    log.warn("Agent {} 返回为空，重试一次", agentType);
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
            var json = parseJson(routing);
            String agent = json.get("agent").asString();
            if ("order".equalsIgnoreCase(agent) || "rag".equalsIgnoreCase(agent)) {
                return agent.toLowerCase();
            }
        } catch (Exception e) {
            log.warn("路由解析失败，原始输出: {}", routing, e);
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
    public static JsonNode parseJson(String rawJson) throws Exception {
        ObjectMapper mapper = new ObjectMapper();

        // 清理步骤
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

        return mapper.readTree(cleanJson);
    }
}