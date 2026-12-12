package com.music.bitchord.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.*
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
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
private object LocalGlassDocument {
    @Volatile private var html: String? = null
    fun load(context: Context): String = html ?: context.assets.open("glass/index.html")
        .bufferedReader().use { it.readText() }.also { html=it }
}

// Only the packaged page gets a private channel. Messages carry bounded
// selections. No JavaScriptInterface, navigation, file or network access.
@SuppressLint("SetJavaScriptEnabled")
private class GlassPage(context: Context) : WebView(context) {
    private var channel: WebMessagePort? = null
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
                return WebResourceResponse("text/plain","utf-8",403,"Blocked",emptyMap(),ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (disposed || channel!=null) return
                android.util.Log.d("PodiumGlass","Document loaded")
                val ports = view.createWebMessageChannel()
                channel = ports[0]
                ports[0].setWebMessageCallback(object: WebMessagePort.WebMessageCallback() {
                    override fun onMessage(port: WebMessagePort, message: WebMessage) {
                        val event = message.data ?: return
                        if (disposed) return
                        if (event=="mounted") {
                            android.util.Log.d("PodiumGlass","Bridge connected")
                            mounted = true
                            applyConfig()
                        } else notifyHost(event)
                    }
                })
                view.postWebMessage(WebMessage("podium",arrayOf(ports[1])),Uri.parse("https://appassets.androidplatform.net"))
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                notifyHost("unavailable")
                return true
            }
        }
        webChromeClient = object: WebChromeClient() {
            override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                if (msg.messageLevel()==ConsoleMessage.MessageLevel.ERROR)
                    android.util.Log.w("PodiumGlass","Renderer error at "+msg.lineNumber())
                return true
            }
        }
        loadDataWithBaseURL(ORIGIN, LocalGlassDocument.load(context), "text/html","UTF-8",null)
    }
    fun disposePage() {
        disposed = true
        runCatching { channel?.close() }
        channel=null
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
    if (!allowed) {
        LaunchedEffect(spec.kind) { android.util.Log.d("PodiumGlass","Native " + spec.kind) }
        return
    }
    val data = remember(spec,rtl,dark) {
        JSONObject().put("kind",spec.kind).put("items",JSONArray(spec.items))
            .put("value",spec.value.toDouble()).put("dark",dark).put("rtl",rtl)
            .put("min",spec.low.toDouble()).put("max",spec.high.toDouble()).put("step",spec.step.toDouble()).toString()
    }
    LaunchedEffect(spec.kind) {
        delay(8000)
        if (!ready.value) {
            android.util.Log.w("PodiumGlass","Timed out " + spec.kind)
            failed.value=true
        }
    }
    // GlassLens swells outside its track. Give the canvas overdraw room
    // without changing the dock's height, shared-element bounds or hit area.
    val extra = if (spec.kind=="dock") Modifier.layout { measurable, bounds ->
        // The host queries maxIntrinsicHeight with Constraints.Infinity
        // during lookahead. This match-parent overlay contributes no size.
        if (!bounds.hasBoundedWidth || !bounds.hasBoundedHeight) {
            layout(0,0) {}
        } else {
            val dx = 16.dp.roundToPx()
            val dy = 22.dp.roundToPx()
            val page = measurable.measure(Constraints.fixed(bounds.maxWidth+2*dx,bounds.maxHeight+2*dy))
            layout(bounds.maxWidth,bounds.maxHeight) { page.place(-dx,-dy) }
        }
    } else Modifier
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
        modifier = modifier.zIndex(if (ready.value) 1f else -1f).then(extra).graphicsLayer {
            alpha = if (ready.value) 1f else .003f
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
