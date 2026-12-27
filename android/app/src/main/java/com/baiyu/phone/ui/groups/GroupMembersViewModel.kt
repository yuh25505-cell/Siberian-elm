package com.baiyu.phone.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.group.GroupAdminFlow
import com.baiyu.phone.domain.group.GroupOpKind
import com.baiyu.phone.domain.group.MemberGenerator
import com.baiyu.phone.domain.group.NpcMembers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 群成员管理：每个操作点完就直接生效并在聊天里留一条提示，权限规则都在 GroupAdminFlow。 */
class GroupMembersViewModel(private val app: BaiyuApp, private val cid: String) : ViewModel() {

    private val flow = GroupAdminFlow(app.db)

    val group = app.characters.observe(cid)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 普通角色 + 本群的 NPC 成员 + 还没进群的 NPC。 */
    val all = combine(app.characters.everyone(), group) { list, g ->
        val ids = g?.members?.split(',')?.toSet().orEmpty()
        val mine = list.filter { it.id in ids }
        list.filter { !NpcMembers.isMember(it) || it.id in ids } + NpcMembers.options(list, mine)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList<CharacterEntity>())

    /** 操作没成功时要显示的提示。 */
    var notice by mutableStateOf<String?>(null)

    /** 正在让 AI 造成员。 */
    var generating by mutableStateOf(false)
        private set

    fun generate(count: Int, wish: String) {
        val name = group.value?.name ?: return
        val cfg = app.apiSettings.config.value
        if (!cfg.ready) {
            notice = "请先到接口设置里填好地址、密钥和模型。"
            return
        }
        generating = true
        viewModelScope.launch {
            try {
                val made = MemberGenerator.generate(cfg, name, count, wish)
                made.forEach { app.db.characterDao().save(it) }
                flow.addMembers(cid, made.map { it.id })
                notice = "${made.size} 位新成员已加入群聊！"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = "生成失败：${e.message}"
            } finally {
                generating = false
            }
        }
    }

    /** 手动创建一个只在本群里出现的新成员。 */
    fun create(name: String, persona: String) = run {
        val ids = group.value?.members?.split(',')?.toSet().orEmpty()
        if (all.value.any { it.id in ids && it.name == name }) {
            notice = "错误：群内已存在名为“$name”的成员！"
            true
        } else {
            val id = newId()
            val now = System.currentTimeMillis()
            app.db.characterDao().save(
                CharacterEntity(
                    id = id,
                    name = name,
                    aiPersona = persona,
                    groupMeta = JSONObject().put("npcMember", "gen-$id").toString(),
                    updatedAt = now,
                    createdAt = now
                )
            )
            val ok = flow.addMembers(cid, listOf(id))
            if (ok) notice = "新成员“$name”已成功加入群聊！"
            ok
        }
    }

    private fun run(block: suspend () -> Boolean) {
        viewModelScope.launch { if (!block()) notice = "你没有权限操作该成员，或者这次操作没有成功。" }
    }

    fun admin(id: String, on: Boolean) = run { flow.byUser(cid, GroupOpKind.ADMIN, id, on = on) }

    fun mute(id: String) = run { flow.byUser(cid, GroupOpKind.MUTE, id) }

    fun unmute(id: String) = run { flow.byUser(cid, GroupOpKind.UNMUTE, id) }

    fun title(id: String, text: String) = run { flow.byUser(cid, GroupOpKind.TITLE, id, text = text) }

    fun kick(id: String) = run { flow.byUser(cid, GroupOpKind.KICK, id) }

    fun transfer(id: String) = run { flow.byUser(cid, GroupOpKind.OWNER, id) }

    fun nick(id: String, text: String) = run { flow.setNick(cid, id, text) }

    fun myName(text: String) = run { flow.setMyName(cid, text) }

    fun add(ids: Set<String>) = run {
        val picked = all.value.filter { it.id in ids }
            .map { NpcMembers.join(it, app.db.characterDao(), app.avatars) }
        flow.addMembers(cid, picked.map { it.id })
    }
}
