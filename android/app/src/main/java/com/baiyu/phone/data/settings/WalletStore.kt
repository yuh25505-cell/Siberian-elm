package com.baiyu.phone.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 我的钱包余额。内部按“分”存，避免小数误差；新用户和网页版一样默认 520 元。 */
class WalletStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("wallet", Context.MODE_PRIVATE)
    private var cents: Long = prefs.getLong(KEY, DEFAULT_CENTS)
    private val state = MutableStateFlow(cents / 100.0)
    val balance: StateFlow<Double> = state

    /** 扣钱。金额无效或余额不够返回 false。 */
    @Synchronized
    fun spend(amount: Double): Boolean {
        val c = toCents(amount)
        if (c <= 0 || c > cents) return false
        write(cents - c)
        return true
    }

    @Synchronized
    fun add(amount: Double) {
        val c = toCents(amount)
        if (c > 0) write(cents + c)
    }

    /** 导入备份时直接设成备份里的余额。 */
    @Synchronized
    fun set(amount: Double) {
        write(toCents(amount).coerceAtLeast(0L))
    }

    private fun write(v: Long) {
        cents = v
        prefs.edit().putLong(KEY, v).apply()
        state.value = v / 100.0
    }

    private fun toCents(a: Double): Long = Math.round(a * 100)

    companion object {
        const val DEFAULT_YUAN = 520.0
        private const val DEFAULT_CENTS = 52000L
        private const val KEY = "cents"
    }
}
