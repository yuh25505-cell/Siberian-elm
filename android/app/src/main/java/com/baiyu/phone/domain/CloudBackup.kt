package com.baiyu.phone.domain

import android.util.Base64
import android.util.Base64OutputStream
import com.baiyu.phone.data.settings.CloudConfig
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.io.RandomAccessFile
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * 把备份文件存到自己的 GitHub 仓库。大文件切成几份：路径.001、路径.002…，
 * 另外用 路径.meta 记一共几份；只有一份时就存在原路径上。
 */
class CloudBackup(private val cfg: CloudConfig) {
    private val token = cfg.token.trim()
    private val user = cfg.user.trim()
    private val repo = cfg.repo.trim().trimEnd('/').substringAfterLast('/').removeSuffix(".git")
    private val path = cfg.path.trim().trim('/').ifEmpty { "baiyu_backup.zip" }

    init {
        if (token.isEmpty() || user.isEmpty() || repo.isEmpty()) error("请先填写 Token、用户名和仓库名")
    }

    fun upload(file: File) {
        val size = file.length()
        val parts = ((size + CHUNK - 1) / CHUNK).toInt().coerceAtLeast(1)
        for (i in 0 until parts) {
            val start = i * CHUNK
            put(if (parts == 1) path else partName(i + 1), file, start, minOf(CHUNK, size - start))
        }
        val meta = File(file.parentFile, "meta.json")
        meta.writeText(JSONObject().put("total_parts", parts).put("timestamp", System.currentTimeMillis()).toString())
        put("$path.meta", meta, 0, meta.length())
    }

    fun download(target: File) {
        val meta = File(target.parentFile, "meta.json")
        val parts = if (get("$path.meta", meta)) {
            JSONObject(meta.readText()).optInt("total_parts", 1)
        } else {
            1
        }
        target.outputStream().use { out ->
            for (i in 1..parts) {
                if (!get(if (parts == 1) path else partName(i), out)) error("未找到备份文件，请检查路径")
            }
        }
    }

    private fun partName(i: Int) = "$path." + i.toString().padStart(3, '0')

    private fun url(name: String): HttpUrl = HttpUrl.Builder().scheme("https").host("api.github.com")
        .addPathSegment("repos").addPathSegment(user).addPathSegment(repo)
        .addPathSegment("contents").addPathSegments(name).build()

    private fun request(name: String, accept: String = "application/vnd.github+json") =
        Request.Builder().url(url(name)).header("Authorization", "Bearer $token").header("Accept", accept)

    /** 文件不存在返回 false。 */
    private fun get(name: String, target: File): Boolean {
        val temp = File(target.parentFile, target.name + ".tmp")
        val ok = temp.outputStream().use { get(name, it) }
        if (ok) temp.renameTo(target) else temp.delete()
        return ok
    }

    private fun get(name: String, out: OutputStream): Boolean {
        return http.newCall(request(name, "application/vnd.github.raw+json").build()).execute().use {
            if (it.code == 404) {
                false
            } else {
                if (!it.isSuccessful) fail(it.code, it.body?.string().orEmpty())
                it.body!!.byteStream().copyTo(out)
                true
            }
        }
    }

    /** 覆盖已有文件时 GitHub 要先给出它的编号。 */
    private fun sha(name: String): String? {
        return http.newCall(request(name).build()).execute().use {
            if (it.code == 404) {
                null
            } else {
                val text = it.body?.string().orEmpty()
                if (!it.isSuccessful) fail(it.code, text)
                JSONObject(text).optString("sha").ifEmpty { null }
            }
        }
    }

    private fun put(name: String, file: File, start: Long, length: Long) {
        val head = JSONObject().put("message", "Backup ${LocalDateTime.now()}")
        sha(name)?.let { head.put("sha", it) }
        val body = object : RequestBody() {
            override fun contentType(): MediaType = "application/json".toMediaType()

            // 边读边转成 Base64 发出去，大文件不用整个放进内存
            override fun writeTo(sink: BufferedSink) {
                sink.writeUtf8(head.toString().dropLast(1) + ",\"content\":\"")
                val b64 = Base64OutputStream(sink.outputStream(), Base64.NO_WRAP or Base64.NO_CLOSE)
                RandomAccessFile(file, "r").use { src ->
                    src.seek(start)
                    val buffer = ByteArray(64 * 1024)
                    var left = length
                    while (left > 0) {
                        val n = src.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
                        if (n < 0) break
                        b64.write(buffer, 0, n)
                        left -= n
                    }
                }
                b64.close()
                sink.writeUtf8("\"}")
            }
        }
        http.newCall(request(name).put(body).build()).execute().use {
            if (!it.isSuccessful) fail(it.code, it.body?.string().orEmpty())
        }
    }

    private fun fail(code: Int, text: String): Nothing {
        if (code == 401) error("Token 无效或过期")
        val message = runCatching { JSONObject(text).optString("message") }.getOrNull().orEmpty()
        error("$code $message".trim())
    }

    private companion object {
        const val CHUNK = 20L * 1024 * 1024
        val http: OkHttpClient = OkHttpClient.Builder()
            .readTimeout(5, TimeUnit.MINUTES).writeTimeout(5, TimeUnit.MINUTES).build()
    }
}
