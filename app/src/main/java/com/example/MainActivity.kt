package com.example

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val APP_ORIGIN = "https://appassets.androidplatform.net"
private const val GAME_URL = "$APP_ORIGIN/assets/Block_Blazer_2D_v7.html"

private val BRIDGE_POLYFILL_JS = """
(function() {
  if (window.__androidPatched) return;
  window.__androidPatched = true;
  function blobToBase64(blob) {
    return new Promise(function(resolve, reject) {
      var reader = new FileReader();
      reader.onloadend = function() { resolve(reader.result); };
      reader.onerror = reject;
      reader.readAsDataURL(blob);
    });
  }
  if (window.AndroidBridge) {
    navigator.canShare = function() { return true; };
    navigator.share = async function(data) {
      var text = (data && data.text) ? String(data.text) : '';
      var file = (data && data.files && data.files[0]) ? data.files[0] : null;
      if (file) {
        var b64 = await blobToBase64(file);
        window.AndroidBridge.shareImageAndText(text, file.name || 'block-blazer.png', b64);
      } else {
        window.AndroidBridge.shareText(text);
      }
    };
    if (navigator.clipboard) {
      navigator.clipboard.writeText = async function(text) {
        window.AndroidBridge.copyText(String(text || ''));
      };
    }
    var origShSave = window.shSave;
    window.shSave = async function() {
      if (typeof SHC !== 'undefined' && SHC && SHC.blob) {
        try {
          var b64 = await blobToBase64(SHC.blob);
          window.AndroidBridge.saveImage(SHC.name || ('block-blazer-' + Date.now() + '.png'), b64);
          return;
        } catch (e) {}
      }
      if (origShSave) origShSave();
    };
  }
})();
""".trimIndent()

private val BACK_HANDLER_JS = """
(function() {
  var shr = document.querySelector('#shr');
  if (shr && shr.classList.contains('show')) { shr.classList.remove('show'); return 'handled'; }
  var ch = document.querySelector('#ch');
  if (ch && ch.classList.contains('show')) {
    if (typeof chQuit === 'function') chQuit();
    return 'handled';
  }
  var over = document.querySelector('#over');
  if (over && over.classList.contains('show')) {
    if (typeof menu === 'function') menu();
    return 'handled';
  }
  var dr = document.querySelector('#dr');
  if (dr && dr.classList.contains('show')) {
    if (typeof duClose === 'function') duClose();
    if (typeof menu === 'function') menu();
    return 'handled';
  }
  var pauseEl = document.querySelector('#pause');
  if (pauseEl && pauseEl.classList.contains('show')) {
    if (typeof resume === 'function') resume();
    return 'handled';
  }
  var du = document.querySelector('#du');
  if (du && du.classList.contains('show')) {
    if (typeof duClose === 'function') duClose();
    return 'handled';
  }
  var ovs = document.querySelectorAll('.ov.dim.show');
  if (ovs.length > 0) {
    if (typeof hideAll === 'function') hideAll();
    return 'handled';
  }
  if (typeof G !== 'undefined' && G && !G.over && !G.paused) {
    if (G.mode !== 'duel' && typeof pause === 'function') {
      pause();
      return 'handled';
    }
  }
  return 'exit';
})();
""".trimIndent()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#14215F")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#14215F"))
        )
        setContent {
            BlockBlazerHost(onExitApp = { finish() })
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BlockBlazerHost(onExitApp: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(AndroidColor.parseColor("#14215F"))
            overScrollMode = WebView.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            addJavascriptInterface(AndroidBridge(context), "AndroidBridge")

            webChromeClient = object : WebChromeClient() {
                private val blankPoster = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                override fun getDefaultVideoPoster(): Bitmap = blankPoster
            }

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    if (uri.scheme == "https" && uri.host == "appassets.androidplatform.net") {
                        val path = uri.path.orEmpty()
                        if (path.startsWith("/assets/")) {
                            val assetName = path.removePrefix("/assets/")
                            return try {
                                val stream = context.assets.open(assetName)
                                val mime = mimeTypeFor(assetName)
                                WebResourceResponse(mime, "UTF-8", stream)
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                    return null
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(BRIDGE_POLYFILL_JS, null)
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url: Uri = request?.url ?: return false
                    return url.host != "appassets.androidplatform.net"
                }
            }

            loadUrl(GAME_URL)
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    webView.onResume()
                    webView.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    webView.onPause()
                    webView.pauseTimers()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    webView.destroy()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler {
        webView.evaluateJavascript(BACK_HANDLER_JS) { result ->
            val trimmed = result?.trim('"')
            if (trimmed == "exit") {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    onExitApp()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(
                        context,
                        context.getString(R.string.press_back_again),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF14215F))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
    }
}

private fun mimeTypeFor(name: String): String = when {
    name.endsWith(".html", ignoreCase = true) -> "text/html"
    name.endsWith(".js", ignoreCase = true) -> "application/javascript"
    name.endsWith(".css", ignoreCase = true) -> "text/css"
    name.endsWith(".png", ignoreCase = true) -> "image/png"
    name.endsWith(".jpg", ignoreCase = true) || name.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
    name.endsWith(".svg", ignoreCase = true) -> "image/svg+xml"
    else -> "application/octet-stream"
}
