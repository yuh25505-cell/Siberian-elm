package com.baiyu.phone.data.tukey

import android.content.Context
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.backup.FileRefs
import com.baiyu.phone.data.files.AvatarStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 兔兔记账的全部数据：账户、记账记录、群聊、群里的 AI 回复、我的设置、自定义分类和账户类型。
 * 存在一份设置文件里，备份时跟设置一起进出。
 */
class TukeyStore(ctx: Context, private val avatars: AvatarStore) {
    private val prefs = ctx.getSharedPreferences("tukey", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val value: StateFlow<TukeyState> = state

    // ---------- 账户 ----------

    fun saveAccount(id: String?, category: String, type: String, name: String, balance: Double, remarks: String) {
        val s = state.value
        if (id == null) {
            save(s.copy(accounts = s.accounts + TukeyAccount(newId(), category, type, name, balance, remarks)))
        } else {
            save(s.copy(accounts = s.accounts.map {
                if (it.id == id) it.copy(name = name, balance = balance, remarks = remarks) else it
            }))
        }
    }

    fun deleteAccount(id: String) {
        val s = state.value
        save(s.copy(accounts = s.accounts.filter { it.id != id }))
    }

    // ---------- 记账记录 ----------

    /** 账户余额怎么变：信用账户花钱余额（欠款）增加、还款减少；其他账户花钱减少、收入增加。 */
    private fun delta(s: TukeyState, acc: TukeyAccount, type: String, amount: Double): Double {
        val credit = s.config.kinds.firstOrNull { it.name == acc.category }?.isAsset == false
        val expense = type == "expense"
        return if (credit == expense) amount else -amount
    }

    fun addRecord(type: String, amount: Double, category: String, remarks: String, accountId: String, timestamp: Long) {
        val s = state.value
        val acc = s.accounts.firstOrNull { it.id == accountId }
        val rec = TukeyRecord(newId(), timestamp, type, amount, category, remarks, accountId, acc?.name.orEmpty())
        val accounts = if (acc == null) s.accounts else s.accounts.map {
            if (it.id == accountId) it.copy(balance = it.balance + delta(s, it, type, amount)) else it
        }
        save(s.copy(accounts = accounts, records = s.records + rec))
    }

    /** 删除一笔记账：关联账户余额按原样回滚，这笔的 AI 回复也一起删。 */
    fun deleteRecord(id: String) {
        val s = state.value
        val rec = s.records.firstOrNull { it.id == id } ?: return
        val accounts = s.accounts.map {
            if (it.id == rec.accountId) it.copy(balance = it.balance - delta(s, it, rec.type, rec.amount)) else it
        }
        save(
            s.copy(
                accounts = accounts,
                records = s.records.filter { it.id != id },
                replies = s.replies.filter { it.recordId != id }
            )
        )
    }

    // ---------- 群里的 AI 回复 ----------

    /** 给这些记账存上成员的回复，并把这些记账标成“已回复”。replies 里每项是 成员编号 对 回复内容。 */
    fun addReplies(recordIds: List<String>, replies: List<Pair<String, String>>) {
        val s = state.value
        val ids = recordIds.toSet()
        val added = recordIds.flatMap { rid -> replies.map { (cid, text) -> TukeyReply(newId(), rid, cid, text) } }
        save(
            s.copy(
                replies = s.replies + added,
                records = s.records.map { if (it.id in ids) it.copy(isRepliedTo = true) else it }
            )
        )
    }

    /** 重生成之前，先把这笔旧的回复清掉。 */
    fun clearReplies(recordId: String) {
        val s = state.value
        save(s.copy(replies = s.replies.filter { it.recordId != recordId }))
    }

    // ---------- 群聊 ----------

    private fun copyAvatar(path: String): String {
        if (path.isBlank()) return ""
        val f = File(path)
        return if (f.isFile) avatars.saveFile(f) else ""
    }

    fun saveGroup(name: String, members: List<TukeyMember>) {
        val s = state.value
        val old = s.group
        val oldById = old?.members?.associateBy { it.id }.orEmpty()
        val built = members.map { oldById[it.id] ?: it.copy(avatar = copyAvatar(it.avatar)) }
        old?.members?.filter { o -> members.none { it.id == o.id } }?.forEach { avatars.delete(it.avatar) }
        save(s.copy(group = TukeyGroup(name, built, old?.reply ?: ReplySettings())))
    }

    fun setReplySettings(r: ReplySettings) {
        val s = state.value
        val g = s.group ?: return
        save(s.copy(group = g.copy(reply = r)))
    }

    /** 解散群聊：以前的记账记录和回复都保留。 */
    fun dissolveGroup() {
        val s = state.value
        s.group?.members?.forEach { avatars.delete(it.avatar) }
        save(s.copy(group = null))
    }

    // ---------- 我的设置 ----------

    fun updateSettings(f: (TukeySettings) -> TukeySettings) {
        val s = state.value
        save(s.copy(settings = f(s.settings)))
    }

    fun setAvatar(path: String) {
        val old = state.value.settings.avatar
        if (!old.startsWith("http")) avatars.delete(old)
        updateSettings { it.copy(avatar = path) }
    }

    // ---------- 自定义分类和账户类型 ----------

    /** type：expense 或 income。 */
    fun addCategory(type: String, name: String, icon: String) {
        val s = state.value
        val c = s.config
        val item = TukeyCategory(name, icon)
        val cfg = if (type == "expense") c.copy(expense = c.expense + item) else c.copy(income = c.income + item)
        save(s.copy(config = cfg))
    }

    fun addAccountType(kind: String, name: String, iconUrl: String) {
        val s = state.value
        val kinds = s.config.kinds.map {
            if (it.name == kind) it.copy(types = it.types + TukeyType(name, iconUrl)) else it
        }
        save(s.copy(config = s.config.copy(kinds = kinds)))
    }

    // ---------- 备份 ----------

    fun export(refs: FileRefs): JSONObject = encode(state.value) { refs.ref(it) }

    /** 导入备份覆盖：没有这一项就清空成初始。 */
    fun restore(o: JSONObject?, file: (String) -> String) {
        save(if (o == null) TukeyState() else decode(o, file))
    }

    // ---------- 存取 ----------

    private fun save(s: TukeyState) {
        state.value = s
        prefs.edit().putString("data", encode(s) { it }.toString()).apply()
    }

    private fun read(): TukeyState {
        val raw = prefs.getString("data", null) ?: return TukeyState()
        return runCatching { decode(JSONObject(raw)) { it } }.getOrDefault(TukeyState())
    }
}

private fun <T> arr(list: List<T>, f: (T) -> JSONObject): JSONArray =
    JSONArray().also { a -> list.forEach { a.put(f(it)) } }

private fun <T> JSONObject.list(name: String, f: (JSONObject) -> T): List<T> {
    val a = optJSONArray(name) ?: return emptyList()
    return (0 until a.length()).map { f(a.getJSONObject(it)) }
}

private fun encode(s: TukeyState, r: (String) -> Any): JSONObject {
    fun p(x: String): Any = if (x.isBlank() || x.startsWith("http")) x else r(x)
    fun cats(l: List<TukeyCategory>) = arr(l) { JSONObject().put("name", it.name).put("icon", p(it.icon)) }
    val group: Any = s.group?.let { g ->
        JSONObject()
            .put("name", g.name)
            .put(
                "members",
                arr(g.members) { m ->
                    JSONObject().put("id", m.id).put("name", m.name).put("avatar", p(m.avatar)).put("persona", m.persona)
                }
            )
            .put(
                "reply",
                JSONObject()
                    .put("threshold", g.reply.threshold)
                    .put("mode", g.reply.mode)
                    .put("randomCount", g.reply.randomCount)
                    .put("specificMemberIds", JSONArray(g.reply.specificMemberIds))
            )
    } ?: JSONObject.NULL
    return JSONObject()
        .put(
            "accounts",
            arr(s.accounts) {
                JSONObject().put("id", it.id).put("category", it.category).put("type", it.type)
                    .put("name", it.name).put("balance", it.balance).put("remarks", it.remarks)
            }
        )
        .put(
            "records",
            arr(s.records) {
                JSONObject().put("id", it.id).put("timestamp", it.timestamp).put("type", it.type)
                    .put("amount", it.amount).put("category", it.category).put("remarks", it.remarks)
                    .put("accountId", it.accountId).put("accountName", it.accountName)
                    .put("isRepliedTo", it.isRepliedTo)
            }
        )
        .put(
            "replies",
            arr(s.replies) {
                JSONObject().put("id", it.id).put("recordId", it.recordId).put("charId", it.charId)
                    .put("content", it.content)
            }
        )
        .put("group", group)
        .put(
            "settings",
            JSONObject().put("avatar", p(s.settings.avatar)).put("username", s.settings.username)
                .put("profession", s.settings.profession).put("syncWithTaobao", s.settings.syncWithTaobao)
        )
        .put(
            "config",
            JSONObject()
                .put("expense", cats(s.config.expense))
                .put("income", cats(s.config.income))
                .put(
                    "kinds",
                    arr(s.config.kinds) { k ->
                        JSONObject()
                            .put("name", k.name)
                            .put("isAsset", k.isAsset ?: JSONObject.NULL)
                            .put("types", arr(k.types) { JSONObject().put("name", it.name).put("iconUrl", p(it.iconUrl)) })
                    }
                )
        )
}

private fun decode(o: JSONObject, f: (String) -> String): TukeyState {
    val group = o.optJSONObject("group")?.let { g ->
        val r = g.optJSONObject("reply")
        TukeyGroup(
            name = g.optString("name"),
            members = g.list("members") {
                TukeyMember(it.optString("id"), it.optString("name"), f(it.optString("avatar")), it.optString("persona"))
            },
            reply = if (r == null) ReplySettings() else ReplySettings(
                threshold = r.optInt("threshold", 1),
                mode = r.optString("mode", "all"),
                randomCount = r.optInt("randomCount", 1),
                specificMemberIds = r.optJSONArray("specificMemberIds")?.let { a ->
                    (0 until a.length()).map { i -> a.getString(i) }
                }.orEmpty()
            )
        )
    }
    val sj = o.optJSONObject("settings")
    val settings = if (sj == null) TukeySettings() else TukeySettings(
        avatar = f(sj.optString("avatar")),
        username = sj.optString("username", "我"),
        profession = sj.optString("profession"),
        syncWithTaobao = sj.optBoolean("syncWithTaobao", false)
    )
    val cj = o.optJSONObject("config")
    fun cats(name: String) = cj!!.list(name) { TukeyCategory(it.optString("name"), f(it.optString("icon"))) }
    val config = if (cj == null) TukeyCatalog.defaultConfig() else TukeyConfig(
        expense = cats("expense"),
        income = cats("income"),
        kinds = cj.list("kinds") { k ->
            TukeyKind(
                name = k.optString("name"),
                isAsset = if (k.isNull("isAsset")) null else k.getBoolean("isAsset"),
                types = k.list("types") { TukeyType(it.optString("name"), f(it.optString("iconUrl"))) }
            )
        }
    )
    return TukeyState(
        accounts = o.list("accounts") {
            TukeyAccount(
                it.optString("id"), it.optString("category"), it.optString("type"),
                it.optString("name"), it.optDouble("balance", 0.0), it.optString("remarks")
            )
        },
        records = o.list("records") {
            TukeyRecord(
                it.optString("id"), it.optLong("timestamp"), it.optString("type"),
                it.optDouble("amount", 0.0), it.optString("category"), it.optString("remarks"),
                it.optString("accountId"), it.optString("accountName"), it.optBoolean("isRepliedTo", false)
            )
        },
        replies = o.list("replies") {
            TukeyReply(it.optString("id"), it.optString("recordId"), it.optString("charId"), it.optString("content"))
        },
        group = group,
        settings = settings,
        config = config
    )
}
