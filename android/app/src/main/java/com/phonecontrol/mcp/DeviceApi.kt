package com.phonecontrol.mcp

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ServerCommand(
    val id: String,
    val client: String?,
    val type: String,
    val args: JSONObject,
    val ttlMs: Long?
)

class DeviceApi(
    private val baseUrl: String,
    private val token: String? = null
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun url(path: String): String = baseUrl.trimEnd('/') + path

    fun health(): Boolean {
        val req = Request.Builder().url(url("/health")).get().build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return false
            val body = res.body?.string() ?: return false
            return JSONObject(body).optBoolean("ok", false)
        }
    }

    fun pair(code: String): String {
        val body = JSONObject().put("code", code).toString()
        val req = Request.Builder()
            .url(url("/device/pair"))
            .post(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (!res.isSuccessful) {
                throw ApiException(json.optString("error", "Eslesme basarisiz (${res.code})"))
            }
            val t = json.optString("token", "")
            if (t.isBlank()) throw ApiException("Sunucu jeton dondurmedi")
            return t
        }
    }

    fun poll(status: JSONObject): ServerCommand? {
        requireToken()
        val body = JSONObject().put("status", status).toString()
        val req = Request.Builder()
            .url(url("/device/poll"))
            .header("Authorization", "Bearer $token")
            .post(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (res.code == 401) throw ApiException("Oturum gecersiz; yeniden eslestirin")
            if (!res.isSuccessful) throw ApiException("Poll hata: ${res.code}")
            val json = JSONObject(text)
            if (json.isNull("command")) return null
            val cmd = json.getJSONObject("command")
            return ServerCommand(
                id = cmd.getString("id"),
                client = cmd.optString("client", null),
                type = cmd.getString("type"),
                args = cmd.optJSONObject("args") ?: JSONObject(),
                ttlMs = if (cmd.has("ttlMs")) cmd.getLong("ttlMs") else null
            )
        }
    }

    fun result(id: String, result: JSONObject): Boolean {
        requireToken()
        val body = JSONObject().put("id", id).put("result", result).toString()
        val req = Request.Builder()
            .url(url("/device/result"))
            .header("Authorization", "Bearer $token")
            .post(body.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) return false
            return JSONObject(text).optBoolean("accepted", false)
        }
    }

    fun stop(): Boolean {
        requireToken()
        val req = Request.Builder()
            .url(url("/device/stop"))
            .header("Authorization", "Bearer $token")
            .post("{}".toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            return res.isSuccessful && JSONObject(text).optBoolean("ok", false)
        }
    }

    private fun requireToken() {
        if (token.isNullOrBlank()) throw ApiException("Cihaz jetonu yok")
    }
}

class ApiException(message: String) : Exception(message)
