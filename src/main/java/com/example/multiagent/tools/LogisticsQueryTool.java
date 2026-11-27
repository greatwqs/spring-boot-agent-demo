package com.example.multiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class LogisticsQueryTool {

    @Tool(name = "query_logistics", description = "查询订单的物流轨迹详情")
    public String queryLogistics(String orderId) {
        log.info("LogisticsQueryTool, queryLogistics, 查询订单的物流轨迹详情：{}", orderId);
        return switch (orderId) {
            case "12345", "123456" -> """
                {
                    "tracking": [
                        {"time": "2026-06-22 08:00", "event": "包裹已揽收"},
                        {"time": "2026-06-22 18:30", "event": "到达分拣中心"},
                        {"time": "2026-06-23 09:00", "event": "派送中"},
                        {"time": "2026-06-23 11:25", "event": "已签收，放在门口"}
                    ],
                    "carrier": "顺丰速运",
                    "contactPhone": "95338"
                }
                """;
            default -> """
                {
                    "error": "未找到物流信息",
                    "orderId": "%s"
                }
                """.formatted(orderId);
        };
    }
}
