package com.baiyu.phone.data.settings

import android.content.Context
import org.json.JSONObject

/** 角色专属的 NovelAI 提示词。useRole 为 false 时用系统默认的。 */
data class NaiRole(val useRole: Boolean = false, val positive: String = "", val negative: String = "") {
    companion object {
        private fun key(cid: String) = "${LookStore.NAI}:$cid"

        fun load(context: Context, cid: String): NaiRole {
            val raw = LookStore.get(context).value.value.picks[key(cid)] ?: return NaiRole()
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return NaiRole()
            return NaiRole(o.optBoolean("useRole"), o.optString("positive"), o.optString("negative"))
        }

        fun save(context: Context, cid: String, r: NaiRole) {
            val o = JSONObject().put("useRole", r.useRole).put("positive", r.positive).put("negative", r.negative)
            LookStore.get(context).pick(key(cid), o.toString())
        }

        /** 这个角色出图时用的正面、负面提示词。 */
        fun prompts(context: Context, cid: String): Pair<String, String> {
            val r = load(context, cid)
            if (r.useRole) return r.positive to r.negative
            val s = Nai.load(context)
            return s.positive to s.negative
        }
    }
}
