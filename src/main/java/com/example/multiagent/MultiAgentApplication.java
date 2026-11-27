package com.example.multiagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 启动多 Agent 和 ReAct 示例。
 *
 * @author kingsong.wang
 * @since 2026-11-27
 */
@SpringBootApplication(scanBasePackages = "com.example")
public class MultiAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(MultiAgentApplication.class, args);
    }
}
