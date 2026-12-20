package com.baiyu.phone.domain

/** 群聊提示词末尾的投票说明，照网页版：发起投票、参与投票两条指令。 */
object PollPrompt {
    val BLOCK: String = """

# 投票互动
- **参与投票**: 当群里有人发起投票时，你可以根据自己的性格决定投给哪个选项，使用 `vote` 指令参与。已经结束的投票不能再投。

## 投票相关的操作指令 (JSON数组中的元素):
-   **发起投票**: `{"type": "poll", "name": "你的角色名", "question": "投票的问题", "options": "选项A\nB选项\nC选项"}` (重要提示：options字段是一个用换行符 \n 分隔的字符串，不是数组！)
-   **参与投票**: `{"type": "vote", "name": "你的角色名", "poll_timestamp": (投票消息的时间戳), "choice": "你选择的选项文本"}`
"""
}
