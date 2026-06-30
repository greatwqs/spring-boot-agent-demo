package com.example.multiagent.agent;

import com.example.multiagent.tools.LogisticsQueryTool;
import com.example.multiagent.tools.OrderQueryTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Slf4j
@Service
public class OrderAgent {
    private final ChatClient chatClient;

    public OrderAgent(ChatClient.Builder builder,
                      OrderQueryTool orderQueryTool,
                      LogisticsQueryTool logisticsQueryTool) {
        this.chatClient = builder.defaultTools(orderQueryTool, logisticsQueryTool).build();
        log.info("OrderAgent 工具已注册: {}, {}", orderQueryTool.getClass().getSimpleName(), logisticsQueryTool.getClass().getSimpleName());
    }

    public Flux<String> handle(String userInput, String history) {
        return chatClient.prompt()
                .system("""
                        你是订单处理Agent。你有以下工具：
                        - query_order: 查询订单状态
                        - query_logistics: 查询物流信息
                        
                        请使用工具解决问题，给出详细解答。
                        """)
                .user("历史：%s\n问题：%s".formatted(history, userInput))
                .stream()
                .content();
    }
}