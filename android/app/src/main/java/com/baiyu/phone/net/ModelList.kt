package com.baiyu.phone.net

import com.baiyu.phone.data.settings.ApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** 向接口要可用的模型名，做法同网页版。 */
object ModelList {
    private val http = OkHttpClient()

    suspend fun fetch(url: String, keys: String): List<String> = withContext(Dispatchers.IO) {
        val base = url.trim().trimEnd('/')
        val key = keys.split(',', '，', '\n').map { it.trim() }.filter { it.isNotEmpty() }.random()
        val gemini = base == ApiConfig.GEMINI_URL
        val request = if (gemini) {
            Request.Builder().url("$base?key=$key").build()
        } else {
            Request.Builder().url("$base/v1/models").header("Authorization", "Bearer $key").build()
        }
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("无法获取模型列表（${response.code}）")
            val array = JSONObject(response.body!!.string()).getJSONArray(if (gemini) "models" else "data")
            (0 until array.length()).map {
                val item = array.getJSONObject(it)
                if (gemini) item.optString("name").substringAfter('/') else item.optString("id")
            }.filter { it.isNotEmpty() }
        }
    }
}
