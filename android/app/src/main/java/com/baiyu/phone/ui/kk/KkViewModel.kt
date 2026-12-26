package com.baiyu.phone.ui.kk

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.baiyu.phone.BaiyuApp
import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.data.entity.MessageType
import com.baiyu.phone.data.kk.KkHouse
import com.baiyu.phone.data.kk.KkStore
import com.baiyu.phone.domain.kk.KkRole
import com.baiyu.phone.domain.kk.KkRunner
import com.baiyu.phone.net.ChatClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** 翻到的一样东西，弹窗里给用户看，可以分享给角色。 */
data class KkFind(val title: String, val content: String, val area: String, val item: String)

/** kk查岗现在在看谁、在哪一页，以及生成和分享。 */
class KkViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BaiyuApp
    private val runner = KkRunner(ChatClient())
    val store = KkStore.get(application)

    /** select、house、area、computer */
    var page by mutableStateOf("select")
    var who by mutableStateOf<CharacterEntity?>(null)
    var areaName by mutableStateOf("")
    /** 电脑里打开的窗口：空是桌面，browser、movies、files、steam。 */
    var window by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
    var toast by mutableStateOf<String?>(null)
        private set
    var find by mutableStateOf<KkFind?>(null)
    /** 选了还没有家的角色时，先问要不要电脑。 */
    var asking by mutableStateOf<CharacterEntity?>(null)
    val opened = mutableStateListOf<String>()

    fun house(): KkHouse? = who?.let { store.value.value[it.id] }

    fun pick(c: CharacterEntity) {
        if (store.value.value[c.id] == null) {
            asking = c
        } else {
            enter(c)
        }
    }

    private fun enter(c: CharacterEntity) {
        if (who?.id != c.id) opened.clear()
        who = c
        page = "house"
    }

    /** 生成或重新生成。 */
    fun generate(c: CharacterEntity, includeComputer: Boolean, again: Boolean) = work {
        val house = runner.generate(app.apiSettings.config.value, role(c), includeComputer)
        store.put(c.id, house)
        opened.clear()
        enter(c)
        if (again) message = "一个全新的家已经生成！"
    }

    fun searchMore() {
        val c = who ?: return
        val old = house() ?: return
        work {
            store.put(c.id, runner.more(app.apiSettings.config.value, role(c), old))
            message = "翻找出了更多新东西！现在可以进入区域或电脑查看了。"
        }
    }

    fun moreGames() {
        val c = who ?: return
        val computer = house()?.computer
        if (computer == null) {
            message = "找不到电脑数据"
            return
        }
        work {
            val added = runner.games(app.apiSettings.config.value, role(c), computer.games)
            val now = store.value.value[c.id] ?: return@work
            val pc = now.computer ?: return@work
            store.put(c.id, now.copy(computer = pc.copy(games = pc.games + added)))
            message = "已添加新的游戏记录！"
        }
    }

    fun deleteGame(index: Int) {
        val c = who ?: return
        val h = house() ?: return
        val pc = h.computer ?: return
        store.put(c.id, h.copy(computer = pc.copy(games = pc.games.filterIndexed { i, _ -> i != index })))
    }

    /** 把线索卡片发到聊天里，不自动让对方回复（和网页版一样）。 */
    fun share(f: KkFind) {
        val c = who ?: return
        find = null
        viewModelScope.launch {
            app.repository.addUserItem(
                c.id,
                MessageType.KK_ITEM,
                "[在你的家里找到了] 在${f.area}的${f.item}里发现了：${f.content}",
                JSONObject().put("area", f.area).put("item", f.item).put("content", f.content).toString(),
            )
            toast = "线索已发送到聊天"
            delay(1800)
            toast = null
        }
    }

    private fun work(block: suspend () -> Unit) {
        if (busy) return
        if (!app.apiSettings.config.value.ready) {
            message = "请先配置接口"
            return
        }
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "生成失败：${e.message}"
            } finally {
                busy = false
            }
        }
    }

    private suspend fun role(c: CharacterEntity): KkRole {
        val myName = c.myName.ifBlank { "我" }
        val hidden = setOf(MessageType.INNER_VOICE, MessageType.SUMMARY)
        val recent = app.db.messageDao().recentDone(c.id, c.maxMemory.coerceAtLeast(1)).reversed()
            .filter { it.type !in hidden }
            .joinToString("\n") { "${if (it.role == "user") myName else c.name}: ${it.content}" }
        val ids = c.linkedWorldBookIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val books = if (ids.isEmpty()) "" else app.db.worldBookDao().getByIds(ids)
            .joinToString("\n\n") { "[${it.name}]: ${it.content}" }
        val world = if (books.isBlank()) "" else "--- 世界观设定 (必须严格遵守) ---\n$books"
        return KkRole(c.name, c.aiPersona, world, recent)
    }
}
