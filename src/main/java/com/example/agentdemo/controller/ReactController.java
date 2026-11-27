package com.example.agentdemo.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.agentdemo.service.ReactService;

/**
 * 接收 ReAct 售后问答请求。
 *
 * @author kingsong.wang
 * @since 2026-11-27
 */
@RestController
@RequestMapping("/agent")
public class ReactController {

    private final ReactService reactService;

    public ReactController(ReactService reactService) {
        this.reactService = reactService;
    }

    @PostMapping("/react")
    public String chat(@RequestBody String userInput) {
        return reactService.execute(userInput);
    }
}
