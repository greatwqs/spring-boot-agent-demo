package com.example.multiagent.memory;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.ai.chat.messages.Message;

@Component
public class ConversationMemory {

    private final Map<String, List<Message>> sessions = new ConcurrentHashMap<>();

    public void addMessage(String sessionId, Message message) {
        sessions.computeIfAbsent(sessionId, k -> java.util.Collections.synchronizedList(new ArrayList<>())).add(message);
    }

    public List<Message> getHistory(String sessionId) {
        return sessions.getOrDefault(sessionId, java.util.Collections.synchronizedList(new ArrayList<>()));
    }

    public String getSummary(String sessionId) {
        List<Message> history = getHistory(sessionId);
        if (history.isEmpty()) return "";

        // 保留最近5轮对话
        int start = Math.max(0, history.size() - 10);
        return history.subList(start, history.size()).stream()
                .map(msg -> msg.getMessageType() + ": " + msg.getText())
                .collect(Collectors.joining("\n"));
    }
}
