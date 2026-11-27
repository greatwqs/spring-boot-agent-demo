package com.example.multiagent.rag;

import jakarta.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import cn.hutool.crypto.digest.MD5;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Lazy
@Service
public class VectorStoreService {

    private final VectorStore vectorStore;

    public VectorStoreService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @PostConstruct
    void initKnowledgeBase() {
        // 初始化知识库
        List<String> docList = List.of(
                "退货政策：签收后7天内可申请无理由退货",
                "退款时效：退货审核通过后3-5个工作日到账",
                "运费说明：质量问题卖家承担运费，非质量问题买家承担"
        );

        List<Document> documents = docList.stream()
                .map(text -> new Document(generateId(text), text, new HashMap<>()))
                .collect(Collectors.toList());
        vectorStore.add(documents);
        log.info("VectorStoreService, initKnowledgeBase, 初始化知识库完成，文档数量: {}", documents.size());
    }

    public String search(String query) {
        log.info("VectorStoreService, search, 查询: {}", query);
        SearchRequest searchRequest = SearchRequest.builder().query(query).topK(99).build();
        log.info("VectorStoreService, search, 查询请求组装参数: {}", searchRequest);
        List<Document> results = vectorStore.similaritySearch(searchRequest);
        return results.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n---\n"));
    }

    public static String generateId(String text) {
        return UUID.nameUUIDFromBytes(MD5.create().digest(text)).toString();
    }
}
