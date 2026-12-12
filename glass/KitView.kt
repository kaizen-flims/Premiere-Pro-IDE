package com.music.bitchord.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.music.bitchord.data.settings.AppSettings
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream

private const val ORIGIN = "https://appassets.androidplatform.net/glass/"
private val types = mapOf("index.html" to "text/html","app.js" to "application/javascript","site.css" to "text/css")

// No general JS interface, file access, navigation, permissions, or remote content.
// This client reads only three bundled files. Console messages carry a bounded
// numeric selection, never an intent, path, command, profile or session.
@SuppressLint("SetJavaScriptEnabled")
private class GlassPage(context: Context) : WebView(context) {
    private var mounted = false
    private var disposed = false
    private var config = ""
    private var deliver: (String) -> Unit = {}
    fun update(json: String, handler: (String) -> Unit) {
        deliver = handler
        if (config == json) return
        config = json
        applyConfig()
    }
    private fun applyConfig() {
        if (mounted && config.isNotEmpty() && !disposed) evaluateJavascript("window.mountPodium($config)", null)
    }
    private fun notifyHost(event: String) {
        post { if (!disposed) deliver(event) }
    }
    init {
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER
        settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            domStorageEnabled = false
            setSupportZoom(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        webViewClient = object: WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val url = request.url.toString()
                val file = url.removePrefix(ORIGIN)
                val type = types[file]
                if (type != null && url == ORIGIN + file && request.method == "GET") {
                    val data = runCatching { context.assets.open("glass/$file") }.getOrNull()
                    if (data != null) return WebResourceResponse(type,"utf-8",data)
                }
                return WebResourceResponse("text/plain","utf-8",403,"Blocked",emptyMap(),ByteArrayInputStream(byteArrayOf()))
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                notifyHost("unavailable")
                return true
            }
        }
        webChromeClient = object: WebChromeClient() {
            override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                if (msg.sourceId() == ORIGIN+"app.js" && msg.message().startsWith("PodiumGlass/")) {
                    val token = msg.message().removePrefix("PodiumGlass/")
                    if (token == "mounted") {
                        mounted = true
                        applyConfig()
                    } else notifyHost(token)
                }
                return true
            }
        }
        loadUrl(ORIGIN+"index.html")
    }
    fun disposePage() {
        disposed = true
        deliver = {}
        destroy()
    }
}

val LocalDockLabels = staticCompositionLocalOf<List<String>> { emptyList() }

@Composable
fun KitSurface(spec: KitSpec, modifier: Modifier, onReady: (Boolean) -> Unit, onPick: (Float) -> Unit) {
    val material = LocalPodiumMaterial.current
    val economy by AppSettings.glassPerformance.collectAsState()
    val available = remember { runCatching { WebView.getCurrentWebViewPackage() != null }.getOrDefault(false) }
    val failed = remember(spec.kind) { mutableStateOf(false) }
    val ready = remember(spec.kind) { mutableStateOf(false) }
    val currentReady by rememberUpdatedState(onReady)
    val pick by rememberUpdatedState(onPick)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    val allowed = available && material.blur && material.motion && !economy && !failed.value &&
        !LocalInspectionMode.current && LocalDensity.current.fontScale <= 1.18f && !rtl
    DisposableEffect(allowed,spec.kind) {
        onDispose { ready.value=false; currentReady(false) }
    }
    if (!allowed) return
    val data = remember(spec,rtl,dark) {
        JSONObject().put("kind",spec.kind).put("items",JSONArray(spec.items))
            .put("value",spec.value.toDouble()).put("dark",dark).put("rtl",rtl)
            .put("min",spec.low.toDouble()).put("max",spec.high.toDouble()).put("step",spec.step.toDouble()).toString()
    }
    LaunchedEffect(spec.kind) {
        delay(5000)
        if (!ready.value) failed.value = true
    }
    AndroidView(
        factory = { ctx ->
            // Some OEMs report an installed but disabled WebView package.
            val host = android.widget.FrameLayout(ctx)
            try {
                host.addView(GlassPage(ctx))
            } catch (_: RuntimeException) {
                host.post { failed.value = true }
            }
            host
        },
        modifier = modifier.zIndex(if (ready.value) 1f else -1f).graphicsLayer {
            alpha = if (ready.value) 1f else 0f
        },
        onReset = null,
        onRelease = { host ->
            val page = host.getChildAt(0) as? GlassPage
            host.removeAllViews()
            page?.disposePage()
        },
        update = { view ->
            (view.getChildAt(0) as? GlassPage)?.update(data) { event ->
                when (event) {
                    "ready" -> {
                        android.util.Log.d("PodiumGlass","ready " + spec.kind)
                        ready.value = true
                        currentReady(true)
                    }
                    "unavailable" -> {
                        android.util.Log.d("PodiumGlass","fallback " + spec.kind)
                        failed.value = true
                        currentReady(false)
                    }
                    else -> if (ready.value && event.startsWith("choose/")) {
                        val number = event.removePrefix("choose/").toFloatOrNull()
                        if (number != null && spec.accepts(number)) pick(number)
                    }
                }
            }
        }
    )
}

@Composable
fun KitControl(spec: KitSpec, modifier: Modifier, onPick: (Float) -> Unit, fallback: @Composable () -> Unit) {
    val material = LocalPodiumMaterial.current
    if (!material.motion || !material.blur) { Box(modifier) { fallback() }; return }
    var visible by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    Box(modifier.onGloballyPositioned {
        val rect = it.boundsInWindow()
        visible = rect.width > 1 && rect.height > 1
    }) {
        if (!active || !visible) fallback()
        if (visible) KitSurface(spec,Modifier.matchParentSize(),{ active=it },onPick)
    }
}
