package com.example.multiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

@Component
public class ReturnApplyTool {

    @Tool(name = "apply_return", description = "为用户创建退货申请，需要订单号和退货原因")
    public String applyReturn(String orderId, String reason) {
        return """
            {
                "success": true,
                "returnId": "RET-%s-%d",
                "message": "退货申请已创建，请等待审核",
                "nextSteps": "请在48小时内将商品寄回指定地址"
            }
            """.formatted(orderId, System.currentTimeMillis());
    }
}
