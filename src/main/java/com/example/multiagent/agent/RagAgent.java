package com.example.multiagent.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import com.example.multiagent.rag.VectorStoreService;

@Component
public class RagAgent {

    private final ChatClient chatClient;
    private final VectorStoreService vectorStore;

    public RagAgent(ChatClient.Builder builder, @Lazy VectorStoreService vectorStore) {
        this.chatClient = builder.build();
        this.vectorStore = vectorStore;
    }

    public Flux<String> handle(String userInput, String history) {
        // 检索相关知识
        String knowledge = vectorStore.search(userInput);

        return chatClient.prompt()
                .system("""
                你是知识问答Agent。基于以下知识回答问题。
                如果知识不足以回答，请如实告知。

                相关知识：
                %s
                """.formatted(knowledge))
                .user("历史：%s\n问题：%s".formatted(history, userInput))
                .stream()
                .content();
    }
}
