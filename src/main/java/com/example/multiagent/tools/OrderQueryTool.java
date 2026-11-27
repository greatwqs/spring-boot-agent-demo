package com.example.multiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class OrderQueryTool {

    @Tool(name = "query_order", description = "根据订单号查询订单状态")
    public String queryOrder(String orderId) {
        log.info("OrderQueryTool, queryOrder, 根据订单号查询订单状态: {}", orderId);
        // 模拟查询
        return switch (orderId) {
            case "12345", "123456" -> """
                {
                    "status": "已签收",
                    "logistics": "已放在门口",
                    "signTime": "2026-06-23 14:30"
                }
                """;
            case "67890" -> """
                {
                    "status": "配送中",
                    "estimatedArrival": "30分钟后",
                    "courierPhone": "13800138000"
                }
                """;
            default -> """
                {
                    "error": "订单不存在",
                    "orderId": "%s"
                }
                """.formatted(orderId);
        };
    }
}
