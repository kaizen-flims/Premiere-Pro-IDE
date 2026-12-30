package com.music.bitchord.founder

import android.content.Context
import android.content.SharedPreferences
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import com.music.bitchord.data.backup.CloudApi
import com.music.bitchord.data.backup.CloudAuth
import com.music.bitchord.data.backup.DriveBackup
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

/** UI state is scoped to a guest installation or a single Podium Air Cloud identity. */
internal object FounderStore {
    var edition by mutableStateOf(Edition())
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    var ready by mutableStateOf(false)
        private set
    var earned by mutableLongStateOf(0L)
        private set
    var gold by mutableStateOf(false)
        private set
    var hinted by mutableStateOf(false)
        private set
    var open by mutableStateOf(false)
    var demo by mutableStateOf(false)
        private set
    private var backup=Celebration()
    var fromLogo by mutableStateOf(false)
        private set
    private var owner:String?=null
    private var guestId=""
    val number:String get() {
        if (!unlocked || demo) return "PREVIEW"
        val seed="podium-27/"+(owner ?: guestId)+"/"+earned
        val digits=java.util.UUID.nameUUIDFromBytes(seed.toByteArray()).mostSignificantBits.ushr(16)
        return (digits % 1000000000000L).toString().padStart(12,'0').chunked(4).joinToString(" ")
    }
    private lateinit var prefs:SharedPreferences
    val unlocked get() = ready && earned>0L
    val active get() = ready && edition.active(now)
    val preview get() = ready && !unlocked && edition.canPreview(now)
    val accent get() = if (unlocked && gold) edition.accent else null
    val showBadge get() = if (unlocked) edition.badge else null
    private val key get() = "edition." + (owner?.let { "user."+it } ?: "local")

    fun bind(ctx:Context, account:String?) {
        prefs=ctx.getSharedPreferences("podium_founder_27",Context.MODE_PRIVATE)
        if (ready && account!=owner) open=false
        owner=account
        guestId=prefs.getString("installation",null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString("installation",it).apply()
        }
        backup=ctx.assets.open("founder/celebration.json").bufferedReader().use {
            Celebration.decode(Json.parseToJsonElement(it.readText()).jsonObject, Celebration())
        }
        val guest=prefs.getLong("edition.local",0L)
        if (account!=null && guest>0L) {
            // Bind an offline discovery once, never to a later account.
            val edit=prefs.edit()
            if (!prefs.contains(key)) {
                edit.putLong(key,guest).putBoolean(key+".gold",prefs.getBoolean("edition.local.gold",false))
            }
            edit.remove("edition.local").remove("edition.local.gold").apply()
        }
        earned=prefs.getLong(key,0L)
        hinted=prefs.getBoolean(key+".hint",false)
        gold=prefs.getBoolean(key+".gold",false)
        val raw=prefs.getString("config",null)
        edition=raw?.let { runCatching { Edition.decode(it,backup) }.getOrNull() } ?: Edition(event=backup)
        now=System.currentTimeMillis()
        ready=true
    }

    fun consumeHint() {
        if (!ready) return
        hinted=true
        prefs.edit().putBoolean(key+".hint",true).apply()
    }

    fun show(previewOnly:Boolean=false,logo:Boolean=false) {
        val time=System.currentTimeMillis()
        if (open || !ready || owner!=DriveBackup.settings.value.account) return
        if (previewOnly) {
            if (!edition.canPreview(time)) return
        } else if (!unlocked) {
            if (!edition.active(time)) return
            earned=time
            consumeHint()
            prefs.edit().putLong(key,earned).apply()
        }
        fromLogo=logo
        demo=previewOnly
        open=true
    }

    fun finish(enabled:Boolean) {
        if (unlocked && !demo) {
            gold=enabled
            prefs.edit().putBoolean(key+".gold",enabled).apply()
        }
        open=false
    }

    suspend fun clock() {
        while (currentCoroutineContext().isActive) {
            now=System.currentTimeMillis()
            val edge=if (now<edition.start) edition.start else edition.end
            delay(if (now>=edge) 60_000L else (edge-now).coerceIn(250L,60_000L))
        }
    }

    suspend fun config() {
        while (currentCoroutineContext().isActive) {
            try {
                val raw=CloudApi.request("/rest/v1/podium_founders_27?id=eq.1&select=enabled,preview,starts_ms,ends_ms,hint,hint_seconds,message,accent,dust,reveal_ms,badge,pressing,celebration,instagram_app_id")
                val fresh=Edition.decode(raw,backup)
                if (raw!=prefs.getString("config",null)) prefs.edit().putString("config",raw).apply()
                edition=fresh
                now=System.currentTimeMillis()
                if (!fresh.enabled && !unlocked) open=false
            } catch (e:CancellationException) { throw e }
            catch (_:Exception) { /* Keep the last valid campaign on a bad connection. */ }
            delay(120000L)
        }
    }

    suspend fun sync(ctx:Context, account:String, local:Long) {
        val path="/rest/v1/podium_founder_unlocks"
        val id=key
        if (local>0L && prefs.getLong(id+".synced",0)==local) return
        while (currentCoroutineContext().isActive && account==owner) {
            try {
                val token=CloudAuth.token(ctx,account)
                val remote=Json.parseToJsonElement(CloudApi.request(path+"?select=earned_ms&limit=1",token))
                    .jsonArray.firstOrNull()?.jsonObject?.get("earned_ms")?.jsonPrimitive?.long
                if (owner!=account || account!=DriveBackup.settings.value.account) return
                if (remote!=null && remote>0) {
                    prefs.edit().putLong(id,remote).putLong(id+".synced",remote).apply()
                    earned=remote
                    return
                }
                if (local>0L) {
                    CloudApi.request(path,token,buildJsonObject { put("earned_ms",local) })
                    prefs.edit().putLong(id+".synced",local).apply()
                    return
                }
                delay(600000L)
            } catch(e:CancellationException) { throw e }
            catch (_:Exception) { delay(120000L) }
        }
    }
}

@Composable
internal fun FounderHost(connected:Boolean, play:(List<com.music.bitchord.data.model.Song>,String)->Boolean) {
    val context=LocalContext.current.applicationContext
    val settings by DriveBackup.settings.collectAsStateWithLifecycle()
    val user=settings.account
    val state=FounderStore
    LaunchedEffect(context,user) {
        state.bind(context,user)
        launch { state.clock() }
        state.config()
    }
    val local=state.earned
    LaunchedEffect(context,user,local,state.ready,settings.needsSignIn) {
        if (state.ready && user!=null && !settings.needsSignIn) state.sync(context,user,local)
    }
    if (state.open) {
        val captured=remember { state.edition }
        FounderDialog(captured,state.demo,connected,play)
    }
}

internal object SleeveIcon {
    private fun component(c:Context,gold:Boolean) =
        ComponentName(c.packageName,"com.music.bitchord.Launcher"+if (gold) "Founder" else "Default")
    fun gold(c:Context)=c.packageManager.getComponentEnabledSetting(component(c,true))==
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    fun choose(c:Context,useGold:Boolean):Boolean = runCatching {
        val pm=c.packageManager
        val on=component(c,useGold)
        val off=component(c,!useGold)
        // Enable first so the launcher is never left without an entry.
        pm.setComponentEnabledSetting(on,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(off,PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)
        true
    }.getOrDefault(false)
}
