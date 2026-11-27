package com.example.multiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class NotificationTool {

    @Tool(name = "send_notification", description = "向用户发送短信通知")
    public String sendNotification(String phoneNumber, String message) {
        // 模拟发送短信
        return """
            {
                "success": true,
                "phone": "%s",
                "messageSent": true,
                "smsId": "SMS-%d"
            }
            """.formatted(phoneNumber, System.currentTimeMillis());
    }
}
