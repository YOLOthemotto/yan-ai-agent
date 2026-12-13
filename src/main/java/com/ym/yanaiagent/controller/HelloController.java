package com.ym.yanaiagent.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "健康检查", description = "应用可用性探测接口")
@RestController
@RequestMapping("/")
public class HelloController {
    @Operation(summary = "健康检查", description = "返回固定状态文本，用于确认应用 HTTP 服务可访问。")
    @GetMapping("/health")
    public String health() {
        return "ok";
    }
}
