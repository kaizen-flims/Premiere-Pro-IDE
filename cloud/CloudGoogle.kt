package com.music.bitchord.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.AtomicFile
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

/** Browser OAuth + PKCE. The music account's WebView/session is never involved. */
internal object CloudGoogle {
    const val REDIRECT = "com.podium.air://cloud-auth/callback"
    private val lock = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(Status())
    val status = _status.asStateFlow()
    data class Status(val busy: Boolean = false, val error: String? = null, val success: Long = 0L)
    private fun file(ctx: Context) = AtomicFile(File(ctx.noBackupFilesDir, "cloud_oauth_pending"))
    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    private fun random() = b64(ByteArray(32).also { SecureRandom().nextBytes(it) })

    /** The only data persisted during the browser round trip is a short-lived PKCE verifier and account binding. */
    suspend fun start(context: Context, link: Boolean = false) {
        val app = context.applicationContext
        try {
            _status.value = Status(busy = true)
            val url = withContext(Dispatchers.IO) {
                lock.withLock {
                    val account = DriveBackup.settings.value.account
                    require(!link || account != null && !CloudAuth.isGoogle(account))
                    require(link || account == null || CloudAuth.isGoogle(account)) {
                        "Link Google from your existing PodiumAir account instead."
                    }
                    val expected = when {
                        CloudAuth.isGoogle(account) -> requireNotNull(account).removePrefix("google:")
                        account != null -> CloudAuth.userId(app,account)
                        else -> null
                    }
                    val verifier = random()
                    val challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))
                    val relative = Uri.parse(if (link) "/auth/v1/user/identities/authorize" else "/auth/v1/authorize")
                        .buildUpon()
                        .appendQueryParameter("provider", "google")
                        .appendQueryParameter("redirect_to", REDIRECT)
                        .appendQueryParameter("code_challenge", challenge)
                        .appendQueryParameter("code_challenge_method", "s256")
                        .appendQueryParameter("prompt", "select_account")
                        .apply { if (link) appendQueryParameter("skip_http_redirect", "true") }
                        .build().toString()
                    val url = if (link) {
                        val response = CloudApi.request(relative, CloudAuth.token(app, requireNotNull(account)))
                        Json.parseToJsonElement(response).jsonObject.getValue("url").jsonPrimitive.content
                    } else CloudApi.BASE + relative
                    val uri = Uri.parse(url)
                    require(uri.scheme == "https" && uri.host in setOf(Uri.parse(CloudApi.BASE).host, "accounts.google.com"))
                    val pending = buildJsonObject {
                        put("verifier", verifier)
                        put("account", account ?: "")
                        put("expected", expected ?: "")
                        put("created", System.currentTimeMillis())
                    }
                    val target = file(app)
                    val writer = target.startWrite()
                    try {
                        writer.write(pending.toString().toByteArray())
                        target.finishWrite(writer)
                    } catch (e: Exception) {
                        target.failWrite(writer)
                        throw e
                    }
                    uri
                }
            }
            _status.value = Status()
            withContext(Dispatchers.Main) {
                app.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (e: CancellationException) {
            _status.value = Status()
            throw e
        }
        catch (_: Exception) {
            _status.value = Status(error = "Unable to open Google sign-in. Try again.")
        }
    }

    /** Consume only our exact callback. PKCE prevents another app exchanging an intercepted code. */
    fun receive(context: Context, intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        if (uri.scheme != "com.podium.air" || uri.host != "cloud-auth" || uri.path != "/callback") return false
        val app = context.applicationContext
        scope.launch {
            lock.withLock {
                try {
                    val pendingFile = file(app)
                    val data = runCatching { Json.parseToJsonElement(pendingFile.readFully().decodeToString()).jsonObject }.getOrNull()
                        ?: return@withLock
                    pendingFile.delete()
                    check(System.currentTimeMillis() - data.getValue("created").jsonPrimitive.long in 0L..600_000L)
                    val account = data.getValue("account").jsonPrimitive.content.ifBlank { null }
                    val expected = data.getValue("expected").jsonPrimitive.content.ifBlank { null }
                    val code = uri.getQueryParameter("code") ?: error("Google sign-in was canceled.")
                    _status.value = Status(busy = true)
                    DriveBackup.completeGoogle(app, account, expected, code, data.getValue("verifier").jsonPrimitive.content)
                    _status.value = Status(success = System.currentTimeMillis())
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    _status.value = Status(error = "Google sign-in could not be completed. Your cloud backups have not been deleted.")
                }
            }
        }
        return true
    }
}
