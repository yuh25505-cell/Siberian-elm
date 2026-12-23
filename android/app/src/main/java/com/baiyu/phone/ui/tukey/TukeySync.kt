package com.baiyu.phone.ui.tukey

import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.taobao.TaobaoStore
import com.baiyu.phone.data.tukey.TukeyRecord
import com.baiyu.phone.data.tukey.TukeyState

/** 桃宝余额加减一笔，并在桃宝钱包明细里记一条。amount 为负是支出。照网页版 updateUserBalanceAndLogTransaction。 */
internal fun syncToTaobao(app: BaiyuApp, amount: Double, description: String) {
    if (amount == 0.0) return
    app.wallet.set(app.wallet.balance.value + amount)
    TaobaoStore.get(app).addRecord(amount, description)
}

/** 记一笔：存记账、改账户余额；开了“同步至桃宝余额”就同时改桃宝余额。 */
internal fun saveTukeyRecord(
    app: BaiyuApp,
    ts: TukeyState,
    type: String,
    amount: Double,
    category: String,
    remarks: String,
    accountId: String,
    time: Long
) {
    app.tukey.addRecord(type, amount, category, remarks, accountId, time)
    if (ts.settings.syncWithTaobao) {
        val signed = if (type == "expense") -amount else amount
        syncToTaobao(app, signed, "[记账同步] $category - ${remarks.ifBlank { "无备注" }}")
    }
}

/** 删一笔记账：账户余额回滚；开了同步的话桃宝余额也回滚。 */
internal fun deleteTukeyRecord(app: BaiyuApp, ts: TukeyState, r: TukeyRecord) {
    if (ts.settings.syncWithTaobao) {
        val back = if (r.type == "expense") r.amount else -r.amount
        syncToTaobao(app, back, "[撤销记账] ${r.category}")
    }
    app.tukey.deleteRecord(r.id)
}
