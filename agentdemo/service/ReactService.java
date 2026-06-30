package com.example.agentdemo.service;

import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.*;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.resolution.StaticToolCallbackResolver;
import org.springframework.ai.tool.resolution.ToolCallbackResolver;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class ReactService {

    private static final int MAX_STEPS = 10;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final OpenAiChatModel chatModel;
    private final ToolCallbackResolver toolCallbackResolver;

    public ReactService(OpenAiChatModel chatModel,
                        List<ToolCallback> toolCallbacks) {
        this.chatModel = chatModel;
        this.toolCallbackResolver = new StaticToolCallbackResolver(toolCallbacks);
    }

    public String execute(String userInput) {
        // 1. 构建初始消息
        List<Message> messages = new ArrayList<>();
        messages.add(buildSystemMessage());
        messages.add(new UserMessage(userInput));

        // 2. ReAct 循环
        for (int step = 1; step <= MAX_STEPS; step++) {
            log.info("=== Step {} ===", step);

            // 2.1 调用 LLM
            ChatResponse response = chatModel.call(
                    new Prompt(messages)
            );

            AssistantMessage assistantMsg = response.getResult().getOutput();
            messages.add(assistantMsg);

            // 2.2 打印 Thought
            log.info("Thought: {}", assistantMsg.getText());

            // 2.3 检查是否有工具调用
            List<AssistantMessage.ToolCall> toolCalls = assistantMsg.getToolCalls();
            if (toolCalls == null || toolCalls.isEmpty()) {
                // 最终答案
                log.info("Final Answer: {}", assistantMsg.getText());
                return assistantMsg.getText();
            }

            // 2.4 执行每个工具调用
            for (AssistantMessage.ToolCall toolCall : toolCalls) {
                log.info("Tool Call json: {}", JSON.toJSONString(toolCall));
                log.info("Tool Call name: {}", toolCall.name());
                log.info("Tool Call: {}", toolCall);
                ToolCallback callback = toolCallbackResolver.resolve(toolCall.name());
                if (callback == null) {
                    log.warn("Unknown tool: {}", toolCall.name());
                    continue;
                }

                // 解析参数
                String args = toolCall.arguments();
                log.info("Action: {}({})", toolCall.name(), args);

                // 执行工具
                String result = callback.call(args);
                log.info("Observation: {}", result);

                // 添加工具响应消息
                messages.add(ToolResponseMessage.builder()
                        .responses(List.of(new ToolResponseMessage.ToolResponse(
                                toolCall.id(),
                                toolCall.name(),
                                result
                        )))
                        .build()
                );
            }
        }

        return "达到最大步骤限制，请简化问题或联系人工客服。";
    }

    private SystemMessage buildSystemMessage() {
        return new SystemMessage("""
            你是一个电商售后助手。请严格按照以下格式回复：

            ## 可用工具
            - query_order(orderId): 查询订单状态
            - query_logistics(orderId): 查询物流轨迹

            ## 回复格式
            每轮回复必须包含两部分：
            1. Thought: 你的推理过程
            2. Action 或 Final Answer

            ### 需要调用工具时：
            Thought: 我需要查询订单信息
            Action: query_order | {"orderId":"12345"}

            ### 已有足够信息时：
            Thought: 我已获得所有必要信息
            Final Answer: 您的订单...
            """);
    }
}
