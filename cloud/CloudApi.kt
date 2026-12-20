package com.music.bitchord.data.backup

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Dedicated client. Neither music-service cookies nor playback headers belong here. */
internal object CloudApi {
    internal const val BASE = "https://fzrwwoxmerbikopwitcf.supabase.co"
    private const val KEY = "sb_publishable_D-KH0fDAYpEgSBF4dgLXdQ_UW0aHSeq"
    private const val TABLE = "/rest/v1/podium_sync_files"
    private const val META = "name,digest,size_bytes,modified_at"
    private val client = OkHttpClient.Builder().followRedirects(false)
        .callTimeout(55, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()

    class Unauthorized : IOException("Sign in to PodiumAir Cloud again.")
    class CloudError(val code: Int, message: String) : IOException(message)

    suspend fun request(path: String, token: String? = null, body: JsonObject? = null,
                        delete: Boolean = false): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(BASE + path).header("apikey", KEY)
        if (token != null) req.header("Authorization", "Bearer $token")
        if (body != null) {
            req.post(body.toString().toRequestBody(json))
            if (path.startsWith(TABLE)) req.header("Prefer", "resolution=merge-duplicates,return=representation")
        }
        if (delete) req.delete()
        client.newCall(req.build()).execute().use { response ->
            if (response.isSuccessful) return@withContext response.body.string()
            val code = response.code
            if (code == 401 && token != null) throw Unauthorized()
            val message = when {
                code == 429 -> "Too many attempts. Please try later."
                code == 409 -> "Username unavailable. Sign in or choose another."
                code == 413 || response.peekBody(1024).string().contains("Backup limit reached") ->
                    "Cloud storage limit reached. Remove an old device backup and try again."
                code in 400..401 && path.contains("grant_type=password") -> "Check your username and password."
                code in 400..401 && !path.startsWith(TABLE) -> "Cloud sign-in could not be completed. Try again."
                else -> "PodiumAir Cloud is unavailable ($code). Try again later."
            }
            if (code >= 500) throw IOException(message)
            throw CloudError(code,message)
        }
    }

    data class CloudFile(val id: String, val digest: String, val modifiedAt: String,
                         val sizeBytes: Long, val properties: Map<String,String>)

    // Only validated names can become local peer directory or month identifiers.
    private val pattern = Regex("""(device|replay)-([a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12})(?:-([0-9]{4}-(?:0[1-9]|1[0-2])))?[.]json[.]gz""")
    internal fun properties(name: String): Map<String,String> {
        val (kind,id,month) = requireNotNull(pattern.matchEntire(name)).destructured
        require((kind == "device") == month.isEmpty())
        return mapOf("kind" to kind, "deviceId" to id, "month" to month)
    }
    private fun metadata(row: JsonElement): CloudFile {
        val obj = row.jsonObject
        val name = obj.getValue("name").jsonPrimitive.content
        return CloudFile(name, obj.getValue("digest").jsonPrimitive.content,
            obj.getValue("modified_at").jsonPrimitive.content,
            obj.getValue("size_bytes").jsonPrimitive.long, properties(name))
    }

    suspend fun listAll(token: String): List<CloudFile> {
        val files = mutableListOf<CloudFile>()
        do {
            val response = request("$TABLE?select=$META&order=name.asc&limit=100&offset=${files.size}",token)
            val page = Json.parseToJsonElement(response).jsonArray
            files.addAll(page.map(::metadata))
        } while (page.size == 100)
        return files
    }

    suspend fun put(token: String, name: String, bytes: ByteArray): CloudFile {
        properties(name)
        require(bytes.size <= 4194304) { "This backup file exceeds 4 MiB." }
        val response = request("$TABLE?on_conflict=owner_id,name&select=$META", token, buildJsonObject {
            put("name", name)
            put("payload", Base64.encodeToString(bytes, Base64.NO_WRAP))
        })
        return metadata(Json.parseToJsonElement(response).jsonArray.single())
    }

    suspend fun download(token: String, id: String, expectedBytes: Long = -1): ByteArray {
        properties(id)
        val response = request("$TABLE?name=eq.$id&select=payload",token)
        val row = Json.parseToJsonElement(response).jsonArray.singleOrNull()
            ?: error("Backup changed. Refresh the device list.")
        val bytes = Base64.decode(row.jsonObject.getValue("payload").jsonPrimitive.content,Base64.DEFAULT)
        check(expectedBytes < 0 || bytes.size.toLong() == expectedBytes) { "Backup changed. Retry sync." }
        return bytes
    }

    suspend fun delete(token: String, id: String) {
        properties(id)
        request("$TABLE?name=eq.$id",token,delete=true)
    }
}
