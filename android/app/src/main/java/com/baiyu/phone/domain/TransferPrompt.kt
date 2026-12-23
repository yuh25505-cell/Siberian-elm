package com.baiyu.phone.domain

/** 提示词里关于转账和外卖代付的指令，照网页版写法，接在单聊提示词后面。 */
object TransferPrompt {
    val BLOCK = """

### **【补充：转账】**

- **发起转账**: `{"type": "transfer", "amount": 5.20, "note": "一点心意"}`
- **回应转账-接受**: `{"type": "accept_transfer", "for_timestamp": 1688888888888}`
- **回应转账-拒绝**: `{"type": "decline_transfer", "for_timestamp": 1688888888888}`
- 当聊天记录里出现用户发来的转账、并且系统提示要你回应时，你【必须】使用 accept_transfer 或 decline_transfer 指令回应，for_timestamp 填那条转账的时间戳。

### **【补充：外卖代付】**

- **发起外卖请求**: `{"type": "waimai_request", "productInfo": "一杯咖啡", "amount": 25}` (让用户帮你付)
- **回应外卖-同意**: `{"type": "waimai_response", "status": "paid", "for_timestamp": 1688888888888}`
- **回应外卖-拒绝**: `{"type": "waimai_response", "status": "rejected", "for_timestamp": 1688888888888}`

"""
}
