package com.baiyu.phone.ui.game

import android.content.Context
import android.net.Uri
import com.baiyu.phone.common.newId
import com.baiyu.phone.data.game.LudoBank
import com.baiyu.phone.data.game.LudoQuestion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** 题库文件的读写，格式和网页版一样，两边导出的文件可以互相导入。 */
internal object LudoBankFile {
    fun fileName(bank: LudoBank): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "[飞行棋题库]${bank.name}-$date.json"
    }

    fun write(context: Context, uri: Uri, bank: LudoBank) {
        val questions = JSONArray()
        bank.questions.forEach {
            questions.put(JSONObject().put("text", it.text).put("type", if (it.both) "both_answer" else "single_answer"))
        }
        val json = JSONObject().put("bankName", bank.name).put("questions", questions)
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入文件")
        output.use { it.write(json.toString(2).toByteArray()) }
    }

    /** 重名时在名字后面加“(导入)”，不覆盖原来的题库。 */
    fun read(context: Context, uri: Uri, existing: List<LudoBank>): LudoBank {
        val input = context.contentResolver.openInputStream(uri) ?: error("无法读取文件")
        val json = JSONObject(input.use { it.readBytes().decodeToString() }.removePrefix("\uFEFF"))
        var name = json.getString("bankName")
        require(name.isNotBlank())
        if (existing.any { it.name == name }) name = "$name (导入)"
        val array = json.getJSONArray("questions")
        val questions = (0 until array.length()).map { i ->
            val q = array.getJSONObject(i)
            LudoQuestion(q.getString("text"), q.optString("type") != "single_answer")
        }
        return LudoBank(newId(), name, questions)
    }
}
