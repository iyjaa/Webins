package com.iydev.webins

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.viewinterop.AndroidView
import com.rk.tabs.base.Tab

private fun toUrl(input: String): String {
    val text = input.trim()
    val local = listOf("localhost", "127.0.0.1", "192.168.").any { text.startsWith(it) }
    return when {
        text.startsWith("http://") || text.startsWith("https://") -> text
        local -> "http://$text"
        "." in text && " " !in text -> "https://$text"
        else -> "https://www.google.com/search?q=${Uri.encode(text)}"
    }
}

class BrowserTab(tabName: String) : Tab() {
    override val name: String = tabName
    override val icon: ImageVector = Icons.Default.Search
    override var title: String by mutableStateOf(tabName)

    private var webView: WebView? = null
    private var address by mutableStateOf("")
    private var progress by mutableStateOf(100)
    private var canBack by mutableStateOf(false)
    private var canForward by mutableStateOf(false)

    override fun onTabAdded() {}

    override fun onTabRemoved() {
        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        webView = null
    }

    // WebView disimpan di tab agar halaman tidak hilang saat pindah tab
    @SuppressLint("SetJavaScriptEnabled")
    private fun obtain(context: Context): WebView {
        webView?.let { if (it.context === context) return it }
        webView?.destroy()
        return WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            // Halaman web tidak boleh membaca file di HP
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    request.url.scheme !in listOf("http", "https")

                override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                    address = url
                }

                override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                    address = url
                    canBack = view.canGoBack()
                    canForward = view.canGoForward()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    this@BrowserTab.progress = newProgress
                }

                override fun onReceivedTitle(view: WebView, pageTitle: String?) {
                    if (!pageTitle.isNullOrBlank()) this@BrowserTab.title = pageTitle.take(20)
                }
            }
            webView = this
            loadUrl("https://www.google.com")
        }
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val focus = LocalFocusManager.current
        val web = remember(context) { obtain(context) }

        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { web.goBack() }, enabled = canBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali")
                }
                IconButton(onClick = { web.goForward() }, enabled = canForward) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Maju")
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Alamat atau pencarian") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (address.isNotBlank()) web.loadUrl(toUrl(address))
                        focus.clearFocus()
                    }),
                )
                IconButton(onClick = { web.reload() }) {
                    Icon(Icons.Default.Refresh, "Muat ulang")
                }
            }
            if (progress < 100) {
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            }
            key(web) {
                AndroidView(
                    factory = { web.also { (it.parent as? ViewGroup)?.removeView(it) } },
                    // clipToBounds: WebView tidak boleh menggambar menutupi address bar
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                )
            }
        }
    }
}
