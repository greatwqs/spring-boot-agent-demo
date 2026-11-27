package com.example.multiagent.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class RouterAgent {

    private final ChatClient chatClient;

    public RouterAgent(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public String route(String userInput, String history) {
        return chatClient.prompt()
                .system("""
                你是路由Agent。根据用户问题和历史，判断应该交给哪个子Agent处理。
                你必须只输出一个 JSON 对象，不能输出任何多余文字或解释。
                格式：
                {"agent":"order","reason":"原因"} 或 {"agent":"rag","reason":"原因"}

                - order: 涉及订单查询、物流、退货等具体订单操作
                - rag: 咨询政策、规则、常见问题等知识性问题
                """)
                .user("历史对话：%s\n当前问题：%s".formatted(history, userInput))
                .call()
                .content();
    }
}
