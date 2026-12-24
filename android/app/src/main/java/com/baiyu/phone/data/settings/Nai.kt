package com.baiyu.phone.data.settings

import android.content.Context
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/** NovelAI 生图设置，默认值和网页版一致。 */
data class NaiSettings(
    val enabled: Boolean = false,
    val model: String = "nai-diffusion-4-5-full",
    val key: String = "",
    val resolution: String = "1024x1024",
    val steps: String = "28",
    val scale: String = "5",
    val sampler: String = "k_euler_ancestral",
    val seed: String = "-1",
    val ucPreset: Int = 1,
    val quality: Boolean = true,
    val smea: Boolean = true,
    val smeaDyn: Boolean = false,
    val positive: String = "masterpiece, best quality, 1girl, beautiful, detailed face, detailed eyes, long hair, anime style",
    val negative: String = "lowres, bad anatomy, bad hands, text, error, missing fingers, extra digit, fewer digits, cropped, worst quality, low quality, normal quality, jpeg artifacts, signature, watermark, username, blurry",
    val proxy: String = "",
)

object Nai {
    private val http = OkHttpClient.Builder().readTimeout(120, TimeUnit.SECONDS).build()

    fun load(context: Context): NaiSettings {
        val d = NaiSettings()
        val raw = LookStore.get(context).value.value.picks[LookStore.NAI] ?: return d
        val o = runCatching { JSONObject(raw) }.getOrNull() ?: return d
        return NaiSettings(
            o.optBoolean("enabled"), o.optString("model", d.model), o.optString("key"),
            o.optString("resolution", d.resolution), o.optString("steps", d.steps), o.optString("scale", d.scale),
            o.optString("sampler", d.sampler), o.optString("seed", d.seed), o.optInt("ucPreset", d.ucPreset),
            o.optBoolean("quality", true), o.optBoolean("smea", true), o.optBoolean("smeaDyn"),
            o.optString("positive", d.positive), o.optString("negative", d.negative), o.optString("proxy"),
        )
    }

    fun save(context: Context, s: NaiSettings) {
        val o = JSONObject().put("enabled", s.enabled).put("model", s.model).put("key", s.key.trim())
            .put("resolution", s.resolution).put("steps", s.steps).put("scale", s.scale)
            .put("sampler", s.sampler).put("seed", s.seed).put("ucPreset", s.ucPreset)
            .put("quality", s.quality).put("smea", s.smea).put("smeaDyn", s.smeaDyn)
            .put("positive", s.positive).put("negative", s.negative).put("proxy", s.proxy.trim())
        LookStore.get(context).pick(LookStore.NAI, o.toString())
    }

    /** 返回图片文件内容，失败抛异常。要在后台线程调用。 */
    fun generate(s: NaiSettings, prompt: String, negative: String): ByteArray {
        val v4 = s.model.contains("nai-diffusion-4")
        val size = s.resolution.split("x")
        val seed = s.seed.toLongOrNull()?.takeIf { it >= 0 } ?: (0L..9999999998L).random()
        val p = JSONObject()
            .put("width", size[0].toInt()).put("height", size[1].toInt())
            .put("scale", s.scale.toDoubleOrNull() ?: 5.0).put("sampler", s.sampler)
            .put("steps", s.steps.toIntOrNull()?.coerceIn(1, 50) ?: 28).put("seed", seed)
            .put("n_samples", 1).put("ucPreset", s.ucPreset).put("qualityToggle", s.quality)
            .put("dynamic_thresholding", false).put("controlnet_strength", 1).put("legacy", false)
            .put("cfg_rescale", 0).put("negative_prompt", negative).put("add_original_image", v4)
        if (v4) {
            fun caption(text: String) = JSONObject().put("base_caption", text).put("char_captions", JSONArray())
            p.put("params_version", 3).put("autoSmea", false).put("noise_schedule", "karras")
                .put("legacy_v3_extend", false).put("skip_cfg_above_sigma", JSONObject.NULL)
                .put("use_coords", false).put("legacy_uc", false)
                .put("normalize_reference_strength_multiple", true).put("inpaintImg2ImgStrength", 1)
                .put("characterPrompts", JSONArray())
                .put("v4_prompt", JSONObject().put("caption", caption(prompt)).put("use_coords", false).put("use_order", true))
                .put("v4_negative_prompt", JSONObject().put("caption", caption(negative)).put("legacy_uc", false))
                .put("deliberate_euler_ancestral_bug", false).put("prefer_brownian", true)
        } else {
            p.put("sm", s.smea).put("sm_dyn", s.smeaDyn).put("noise_schedule", "native")
        }
        val body = JSONObject().put("input", prompt).put("model", s.model).put("action", "generate").put("parameters", p)
        var url = "https://image.novelai.net/ai/generate-image" + if (v4) "-stream" else ""
        if (s.proxy.isNotBlank()) url = s.proxy.trim() + URLEncoder.encode(url, "UTF-8")
        val request = Request.Builder().url(url).header("Authorization", "Bearer ${s.key.trim()}")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(request).execute().use {
            val bytes = it.body!!.bytes()
            if (!it.isSuccessful) error("${it.code} ${String(bytes).take(200)}")
            return decode(bytes)
        }
    }

    private fun decode(bytes: ByteArray): ByteArray {
        if (bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            ZipInputStream(bytes.inputStream()).use { zip ->
                zip.nextEntry ?: error("返回的压缩包是空的")
                return zip.readBytes()
            }
        }
        // V4 返回的是一行行的事件，从后往前找最终图片
        for (line in String(bytes).lines().asReversed()) {
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            val o = runCatching { JSONObject(data) }.getOrNull()
            val b64 = if (o == null) data else o.optString("image").ifBlank { o.optString("data") }
            if (b64.startsWith("iVBOR") || b64.startsWith("/9j/")) return Base64.decode(b64, Base64.DEFAULT)
        }
        error("没有拿到图片")
    }
}
