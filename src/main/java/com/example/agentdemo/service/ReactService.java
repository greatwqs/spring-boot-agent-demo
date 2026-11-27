package com.example.agentdemo.service;

import java.util.List;

import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.stereotype.Service;

import com.example.multiagent.tools.LogisticsQueryTool;
import com.example.multiagent.tools.OrderQueryTool;

import lombok.extern.slf4j.Slf4j;

/**
 * 通过有限轮次的模型调用和工具执行处理售后问题。
 *
 * @author kingsong.wang
 * @since 2026-11-27
 */
@Slf4j
@Service
public class ReactService {

    private static final int MAX_STEPS = 10;
    private static final String SYSTEM_PROMPT = """
            你是电商售后助手。需要订单状态或物流信息时，请调用相应工具，
            然后根据工具返回的结果回答用户。
            """;

    private final OpenAiChatModel chatModel;
    private final ToolCallingManager toolCallingManager;
    private final ToolCallingChatOptions chatOptions;

    public ReactService(OpenAiChatModel chatModel,
                        ToolCallingManager toolCallingManager,
                        OrderQueryTool orderQueryTool,
                        LogisticsQueryTool logisticsQueryTool) {
        this.chatModel = chatModel;
        this.toolCallingManager = toolCallingManager;
        MethodToolCallbackProvider callbackProvider = MethodToolCallbackProvider.builder()
                .toolObjects(orderQueryTool, logisticsQueryTool)
                .build();
        this.chatOptions = chatModel.getOptions().mutate()
                .toolCallbacks(callbackProvider.getToolCallbacks())
                .build();
    }

    public String execute(String userInput) {
        List<Message> messages = List.of(new SystemMessage(SYSTEM_PROMPT), new UserMessage(userInput));

        for (int step = 1; step <= MAX_STEPS; step++) {
            log.info("ReactService, execute, 执行第 {} 轮", step);
            Prompt prompt = new Prompt(messages, chatOptions);
            ChatResponse response = chatModel.call(prompt);
            if (!response.hasToolCalls()) {
                return response.getResult().getOutput().getText();
            }

            // 将工具执行结果与当前对话一起交给模型。
            messages = toolCallingManager.executeToolCalls(prompt, response).conversationHistory();
        }

        return "达到最大步骤限制，请简化问题或联系人工客服。";
    }
}
