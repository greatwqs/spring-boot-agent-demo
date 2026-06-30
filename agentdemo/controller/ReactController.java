package com.example.agentdemo.controller;

import com.example.agentdemo.service.ReactService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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