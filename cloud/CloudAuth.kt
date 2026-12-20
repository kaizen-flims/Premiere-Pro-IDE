package com.music.bitchord.data.backup

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object CloudAuth {
    private const val ALIAS = "podium_air_cloud_v1"
    private const val ACCOUNT = "/functions/v1/podium-account"
    private const val TOKEN = "/auth/v1/token?grant_type="
    private val lock = Mutex()
    private var access: String? = null
    private var user: String? = null
    private var expires = 0L

    private fun storage(ctx: Context, account: String) = AtomicFile(File(ctx.noBackupFilesDir,
        if (isGoogle(account)) ALIAS + "_google" else ALIAS))
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(ALIAS, null) as? SecretKey ?:
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
                generateKey()
            }
    }

    private fun read(ctx: Context, username: String): String {
        try {
            val bytes = storage(ctx,username).readFully()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes,0,12))
            cipher.updateAAD(username.toByteArray())
            return cipher.doFinal(bytes,12,bytes.size-12).decodeToString()
        } catch (_: Exception) {
            throw DriveBackup.NeedsSignIn()
        }
    }

    private fun session(ctx: Context, username: String, response: String): String {
        val data = Json.parseToJsonElement(response).jsonObject
        val identity = data.getValue("user").jsonObject
        if (isGoogle(username)) {
            check(identity.getValue("id").jsonPrimitive.content == username.removePrefix("google:"))
        } else {
            check(identity.getValue("email").jsonPrimitive.content == "$username@login.podiumair.invalid")
        }
        val token = data.getValue("access_token").jsonPrimitive.content
        val refresh = data.getValue("refresh_token").jsonPrimitive.content
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key())
        cipher.updateAAD(username.toByteArray())
        check(cipher.iv.size == 12)
        val bytes = cipher.iv + cipher.doFinal(refresh.toByteArray())
        val file = storage(ctx,username)
        val writer = file.startWrite()
        try {
            writer.write(bytes)
            file.finishWrite(writer)
        } catch (e: Exception) {
            file.failWrite(writer)
            throw e
        }
        access = token
        user = username
        expires = System.currentTimeMillis() + (data.getValue("expires_in").jsonPrimitive.long-90)*1000L
        return token
    }

    private suspend fun account(username: String, password: String, action: String) {
        CloudApi.request(ACCOUNT, body = buildJsonObject {
            put("username",username)
            put("password",password)
            put("action",action)
        })
    }

    suspend fun login(ctx: Context, username: String, password: String, create: Boolean) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                require(username.matches(Regex("[a-z0-9_]{3,24}"))) { "Use 3–24 letters, digits or underscores." }
                require(password.length >= 10 && password.toByteArray().size <= 72) {
                    "Use at least 10 characters and at most 72 bytes."
                }
                if (create) account(username,password,"register")
                val response = CloudApi.request(TOKEN+"password",body = buildJsonObject {
                    put("email","$username@login.podiumair.invalid")
                    put("password",password)
                })
                session(ctx,username,response)
            }
        }

    suspend fun token(ctx: Context, username: String, failed: String? = null): String =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val current = access
                if (username == user && current != null && current != failed && expires > System.currentTimeMillis())
                    return@withLock current
                try {
                    val refresh = read(ctx,username)
                    session(ctx,username,CloudApi.request(TOKEN+"refresh_token", body = buildJsonObject {
                        put("refresh_token",refresh)
                    }))
                } catch (e: CloudApi.CloudError) {
                    if (e.code in 400..401) throw DriveBackup.NeedsSignIn()
                    throw e
                }
            }
        }

    internal fun isGoogle(account: String?) = account?.startsWith("google:") == true

    data class GoogleSession(val account: String, val displayName: String, val token: String)

    suspend fun exchangeGoogle(ctx: Context, code: String, verifier: String, expectedId: String?): GoogleSession =
        withContext(Dispatchers.IO) {
            lock.withLock {
                val response = CloudApi.request(TOKEN + "pkce", body = buildJsonObject {
                    put("auth_code", code)
                    put("code_verifier", verifier)
                })
                val data = Json.parseToJsonElement(response).jsonObject.getValue("user").jsonObject
                val id = data.getValue("id").jsonPrimitive.content
                require(runCatching { java.util.UUID.fromString(id).toString() == id }.getOrDefault(false))
                check(expectedId == null || expectedId == id) { "That Google account is not linked to this PodiumAir account." }
                val google = data["identities"]?.jsonArray?.firstOrNull {
                    it.jsonObject["provider"]?.jsonPrimitive?.content == "google"
                }?.jsonObject ?: error("Google identity was not verified.")
                val identityData = google["identity_data"]?.jsonObject
                val displayName = identityData?.get("email")?.jsonPrimitive?.contentOrNull
                    ?: data["email"]?.jsonPrimitive?.contentOrNull ?: "Google account"
                val key = "google:$id"
                GoogleSession(key, displayName, session(ctx,key,response))
            }
        }

    suspend fun userId(ctx: Context, account: String): String {
        val response = CloudApi.request("/auth/v1/user", token(ctx,account))
        return Json.parseToJsonElement(response).jsonObject.getValue("id").jsonPrimitive.content
    }

    suspend fun removeGoogle(ctx: Context, account: String) {
        require(isGoogle(account))
        CloudApi.request(ACCOUNT, token(ctx,account), buildJsonObject { put("action", "delete-google") })
    }

    suspend fun remove(username: String, password: String) = account(username,password,"delete")

    suspend fun forget(ctx: Context): String? = withContext(Dispatchers.IO) {
        lock.withLock {
            val previous = access
            access = null
            user = null
            expires = 0L
            storage(ctx, "legacy").delete()
            storage(ctx, "google:").delete()
            previous
        }
    }
}
