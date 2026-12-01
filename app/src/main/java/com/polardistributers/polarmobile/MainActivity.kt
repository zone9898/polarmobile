package com.polardistributers.polarmobile

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private val NAVY = Color(0xFF081C31)
private val PANEL = Color(0xFF0E2A46)
private val LINE = Color(0xFF1F4D78)
private val ICE = Color(0xFF7EC8F2)
private val ON_ICE = Color(0xFF06223D)
private val MUTED = Color(0xFF9DB8CF)
private val BAD = Color(0xFFF28B82)

private enum class Screen { CONNECT, WEB }

/**
 * PolarClips for Android.
 *
 * The heavy work (speech recognition, cutting clips) is done by PolarClips on your PC.
 * This app is the phone side: it remembers your PC's address and shows the PolarClips page,
 * lets you pick videos from the phone, and saves clips to the phone's Downloads folder.
 */
class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var webView: WebView

    private var screen by mutableStateOf(Screen.CONNECT)
    private var errorText by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(false)

    private var allowedHost: String? = null
    private var chooserCallback: ValueCallback<Array<Uri>>? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private val chooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            chooserCallback?.onReceiveValue(uris)
            chooserCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("polar", Context.MODE_PRIVATE)
        webView = buildWebView()

        val saved = prefs.getString("base", null)
        if (!saved.isNullOrEmpty()) {
            allowedHost = Uri.parse(saved).host
            screen = Screen.WEB
            loading = true
            webView.loadUrl(saved)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> exitFullscreen()
                    screen == Screen.WEB && webView.canGoBack() -> webView.goBack()
                    else -> finish()
                }
            }
        })

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = ICE, background = NAVY, surface = PANEL)) {
                Root()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.destroy()
        super.onDestroy()
    }

    // ----- the web view -----

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView(): WebView {
        val wv = WebView(this)
        wv.setBackgroundColor(0xFF081C31.toInt())
        wv.keepScreenOn = true
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.mediaPlaybackRequiresUserGesture = false
        wv.settings.allowFileAccess = false
        wv.settings.setSupportZoom(false)
        CookieManager.getInstance().setAcceptCookie(true)

        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == allowedHost) return false
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url))
                } catch (e: Exception) {
                    // nothing can open this link
                }
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                loading = true
                errorText = null
            }

            override fun onPageFinished(view: WebView, url: String?) {
                loading = false
                if (url != null && errorText == null && Uri.parse(url).host == allowedHost) {
                    prefs.edit().putString("base", baseOf(url)).apply()
                }
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    loading = false
                    errorText = "Could not reach your PC (${error.description}). " +
                        "Check that PolarClips is open on the PC with Phone mode on, " +
                        "and that this phone is on the same Wi-Fi."
                }
            }
        }

        wv.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                chooserCallback?.onReceiveValue(null)
                chooserCallback = filePathCallback
                return try {
                    chooserLauncher.launch(fileChooserParams.createIntent())
                    true
                } catch (e: Exception) {
                    chooserCallback = null
                    false
                }
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                (window.decorView as ViewGroup).addView(
                    view,
                    ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                )
                setFullscreen(true)
            }

            override fun onHideCustomView() {
                exitFullscreen()
            }
        }

        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            saveToDownloads(url, userAgent, contentDisposition, mimeType)
        }
        return wv
    }

    private fun exitFullscreen() {
        customView?.let { (window.decorView as ViewGroup).removeView(it) }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        setFullscreen(false)
    }

    private fun setFullscreen(on: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Saves a clip into the phone's Downloads folder (no storage permission needed on Android 10+). */
    private fun saveToDownloads(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
        Toast.makeText(this, "Downloading $name ...", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.setRequestProperty("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                if (userAgent != null) conn.setRequestProperty("User-Agent", userAgent)
                conn.connect()
                if (conn.responseCode !in 200..299) throw IOException("The PC answered with ${conn.responseCode}")

                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType ?: "video/mp4")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = contentResolver
                val target = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IOException("Could not create the file")
                val out = resolver.openOutputStream(target) ?: throw IOException("Could not open the file")
                out.use { output -> conn.inputStream.use { input -> input.copyTo(output) } }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(target, values, null, null)
                runOnUiThread {
                    Toast.makeText(this, "Saved to Downloads: $name", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun baseOf(url: String): String {
        val u = Uri.parse(url)
        val port = if (u.port != -1) ":${u.port}" else ""
        return "${u.scheme}://${u.host}$port/"
    }

    private fun connect(raw: String) {
        var url = raw.trim()
        if (url.isEmpty()) {
            errorText = "Please enter the address shown in PolarClips on your PC."
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://$url"
        val host = Uri.parse(url).host
        if (host.isNullOrEmpty()) {
            errorText = "That address does not look right."
            return
        }
        allowedHost = host
        errorText = null
        loading = true
        screen = Screen.WEB
        webView.loadUrl(url)
    }

    // ----- the screens -----

    @Composable
    private fun Root() {
        Box(
            Modifier
                .fillMaxSize()
                .background(NAVY)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
        ) {
            if (screen == Screen.WEB) WebScreen() else ConnectScreen()
        }
    }

    @Composable
    private fun WebScreen() {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().background(PANEL).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("PolarClips", color = ICE, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { errorText = null; webView.reload() }) { Text("Reload", color = Color.White) }
                TextButton(onClick = { errorText = null; screen = Screen.CONNECT }) { Text("Change PC", color = Color.White) }
            }
            if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = ICE, trackColor = LINE)
            }
            Box(Modifier.fillMaxSize()) {
                AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
                val message = errorText
                if (message != null) {
                    Column(
                        Modifier.fillMaxSize().background(NAVY).padding(24.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Can't reach your PC", color = ICE, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(message, color = BAD, fontSize = 14.sp)
                        Spacer(Modifier.height(20.dp))
                        Row {
                            Button(
                                onClick = { errorText = null; webView.reload() },
                                colors = ButtonDefaults.buttonColors(containerColor = ICE, contentColor = ON_ICE)
                            ) { Text("Try again") }
                            Spacer(Modifier.width(12.dp))
                            TextButton(onClick = { errorText = null; screen = Screen.CONNECT }) {
                                Text("Change address", color = ICE)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ConnectScreen() {
        var text by rememberSaveable { mutableStateOf(prefs.getString("base", "") ?: "") }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("PolarClips", color = ICE, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Connect to PolarClips on your PC", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                "1. On your PC, open PolarClips and press Phone mode.\n" +
                    "2. Make sure this phone is on the same Wi-Fi as the PC.\n" +
                    "3. Type or paste the address it shows. Tip: press Copy link on the PC and send it to yourself.",
                color = MUTED,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Address") },
                placeholder = { Text("http://192.168.1.20:8765/?key=...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = ICE,
                    unfocusedBorderColor = LINE,
                    focusedLabelColor = ICE,
                    unfocusedLabelColor = MUTED,
                    cursorColor = ICE
                )
            )
            Spacer(Modifier.height(12.dp))
            Row {
                TextButton(onClick = {
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = clipboard.primaryClip
                    val pasted = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).text?.toString() else null
                    if (!pasted.isNullOrEmpty()) text = pasted
                }) { Text("Paste", color = ICE) }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { connect(text) },
                    colors = ButtonDefaults.buttonColors(containerColor = ICE, contentColor = ON_ICE)
                ) { Text("Connect") }
            }
            val message = errorText
            if (message != null) {
                Spacer(Modifier.height(12.dp))
                Text(message, color = BAD, fontSize = 14.sp)
            }
        }
    }
}
