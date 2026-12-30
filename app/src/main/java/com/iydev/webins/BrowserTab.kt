package com.iydev.webins

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rk.tabs.base.Tab
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// To add a new search engine, just extend this list
private enum class Engine(val label: String, val home: String, val search: String) {
    GOOGLE("Google", "https://www.google.com", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com", "https://www.bing.com/search?q="),
    BRAVE("Brave", "https://search.brave.com", "https://search.brave.com/search?q="),
    STARTPAGE(
        "Startpage",
        "https://www.startpage.com",
        "https://www.startpage.com/sp/search?query=",
    ),
}

private fun prefs(context: Context) = context.getSharedPreferences("webins", Context.MODE_PRIVATE)

private fun savedEngine(context: Context): Engine {
    val saved = prefs(context).getString("engine", null)
    return Engine.values().firstOrNull { it.name == saved } ?: Engine.GOOGLE
}

private data class Download(val url: String, val userAgent: String, val fileName: String)

private const val DEFAULT_FOLDER = "/storage/emulated/0/Download"

// Never overwrite existing files: a.zip, a (1).zip, dst.
private fun freeFile(dir: File, name: String): File {
    var file = File(dir, name)
    var n = 1
    val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    while (file.exists()) file = File(dir, "${name.removeSuffix(ext)} (${n++})$ext")
    return file
}

private fun startDownload(context: Context, item: Download, folder: String, name: String) {
    val app = context.applicationContext
    fun toast(text: String) =
        Handler(Looper.getMainLooper()).post { Toast.makeText(app, text, Toast.LENGTH_LONG).show() }
    toast("Downloading $name")
    thread {
        var part: File? = null
        try {
            val dir = File(folder)
            if (!dir.isDirectory && !dir.mkdirs())
                error("Cannot create folder, check storage permission")
            var url = URL(item.url)
            var connection: HttpURLConnection
            var redirects = 0
            while (true) {
                connection = url.openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.setRequestProperty("User-Agent", item.userAgent)
                // Read cookies per URL so they don't leak to other sites on redirect
                CookieManager.getInstance().getCookie(url.toString())?.let {
                    connection.setRequestProperty("Cookie", it)
                }
                if (connection.responseCode !in 300..399) break
                val next =
                    connection.getHeaderField("Location") ?: error("Redirect without a destination")
                if (++redirects > 8) error("Too many redirects")
                url = URL(url, next)
                connection.disconnect()
            }
            if (connection.responseCode !in 200..299)
                error("Server responded ${connection.responseCode}")
            val temp = File.createTempFile("webins", ".part", dir)
            part = temp
            val size = connection.contentLengthLong
            val copied =
                connection.inputStream.use { input -> temp.outputStream().use { input.copyTo(it) } }
            if (size >= 0 && copied != size) error("Download interrupted")
            val target = freeFile(dir, name)
            if (!temp.renameTo(target)) error("Cannot save file")
            toast("Saved: ${target.absolutePath}")
        } catch (e: Exception) {
            part?.delete()
            toast("Download failed: ${e.message}")
        }
    }
}

private const val STORAGE_ROOT = "/storage/emulated/0"

// Read-only picker: browse and select, nothing can be changed here
@Composable
private fun UploadPicker(multiple: Boolean, onResult: (List<File>?) -> Unit) {
    var dir by remember { mutableStateOf(File(STORAGE_ROOT)) }
    var selected by remember { mutableStateOf(setOf<File>()) }
    var entries by remember { mutableStateOf<List<Pair<File, Boolean>>?>(emptyList()) }
    LaunchedEffect(dir) {
        entries = emptyList()
        entries =
            withContext(Dispatchers.IO) {
                dir.listFiles()
                    ?.map { it to it.isDirectory }
                    ?.sortedWith(
                        compareBy<Pair<File, Boolean>> { !it.second }
                            .thenBy { it.first.name.lowercase() }
                    )
            }
    }
    fun toggle(file: File) {
        selected =
            when {
                file in selected -> selected - file
                multiple -> selected + file
                else -> setOf(file)
            }
    }
    AlertDialog(
        onDismissRequest = { onResult(null) },
        title = { Text(if (multiple) "Upload files" else "Upload a file") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { dir.parentFile?.let { dir = it } },
                        enabled = dir.path != STORAGE_ROOT,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Up")
                    }
                    Text(
                        dir.path.removePrefix(STORAGE_ROOT).ifEmpty { "Internal storage" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val list = entries
                if (list == null) {
                    Text("Cannot read this folder. Check storage permission.")
                } else {
                    LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                        items(list, key = { it.first.path }) { (file, isDir) ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { if (isDir) dir = file else toggle(file) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (isDir) "📁" else "📄")
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    file.name,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!isDir)
                                    Checkbox(
                                        checked = file in selected,
                                        onCheckedChange = { toggle(file) },
                                    )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected.isNotEmpty(), onClick = { onResult(selected.toList()) }) {
                Text("Upload (${selected.size})")
            }
        },
        dismissButton = { TextButton(onClick = { onResult(null) }) { Text("Cancel") } },
    )
}

private fun toUrl(input: String, engine: Engine): String {
    val text = input.trim()
    val local = listOf("localhost", "127.0.0.1", "192.168.").any { text.startsWith(it) }
    return when {
        text.startsWith("http://") || text.startsWith("https://") -> text
        local -> "http://$text"
        "." in text && " " !in text -> "https://$text"
        else -> engine.search + Uri.encode(text)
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
    private var pending by mutableStateOf<Download?>(null)

    // Set while a page is waiting for the user to pick files
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var uploadMultiple by mutableStateOf<Boolean?>(null)

    // Every callback must be answered once, otherwise the upload button stops working
    private fun finishUpload(files: List<File>?) {
        fileCallback?.onReceiveValue(files?.map { Uri.fromFile(it) }?.toTypedArray())
        fileCallback = null
        uploadMultiple = null
    }

    override fun onTabAdded() {}

    override fun onTabRemoved() {
        finishUpload(null)
        webView?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.destroy()
        }
        webView = null
    }

    // Keep the WebView in the tab so the page survives tab switches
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
            // Web pages must not read files on the device
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient =
                object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean = request.url.scheme !in listOf("http", "https")

                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        address = url
                    }

                    override fun doUpdateVisitedHistory(
                        view: WebView,
                        url: String,
                        isReload: Boolean,
                    ) {
                        address = url
                        canBack = view.canGoBack()
                        canForward = view.canGoForward()
                    }
                }
            webChromeClient =
                object : WebChromeClient() {
                    override fun onShowFileChooser(
                        view: WebView,
                        callback: ValueCallback<Array<Uri>>,
                        params: WebChromeClient.FileChooserParams,
                    ): Boolean {
                        finishUpload(null)
                        fileCallback = callback
                        uploadMultiple =
                            params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
                        return true
                    }

                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        this@BrowserTab.progress = newProgress
                    }

                    override fun onReceivedTitle(view: WebView, pageTitle: String?) {
                        if (!pageTitle.isNullOrBlank()) this@BrowserTab.title = pageTitle.take(20)
                    }
                }
            setDownloadListener { url, userAgent, disposition, mimeType, _ ->
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    pending =
                        Download(url, userAgent, URLUtil.guessFileName(url, disposition, mimeType))
                } else {
                    Toast.makeText(
                            context,
                            "This download type is not supported yet",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                }
            }
            webView = this
            loadUrl(savedEngine(context).home)
        }
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val focus = LocalFocusManager.current
        val web = remember(context) { obtain(context) }

        uploadMultiple?.let { multiple -> UploadPicker(multiple) { finishUpload(it) } }

        pending?.let { item ->
            var name by remember(item) { mutableStateOf(item.fileName) }
            var folder by
                remember(item) {
                    mutableStateOf(prefs(context).getString("folder", null) ?: DEFAULT_FOLDER)
                }
            val valid =
                name.isNotBlank() &&
                    '/' !in name &&
                    name != "." &&
                    name != ".." &&
                    folder.startsWith("/")
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text("Download file") },
                text = {
                    Column {
                        Text("From: ${Uri.parse(item.url).host}")
                        OutlinedTextField(name, { name = it }, label = { Text("File name") })
                        OutlinedTextField(
                            folder,
                            { folder = it },
                            label = { Text("Destination folder") },
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = valid,
                        onClick = {
                            prefs(context).edit().putString("folder", folder).apply()
                            startDownload(context, item, folder, name)
                            pending = null
                        },
                    ) {
                        Text("Download")
                    }
                },
                dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
            )
        }

        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { web.goBack() }, enabled = canBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
                IconButton(onClick = { web.goForward() }, enabled = canForward) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Forward")
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Address or search") },
                    keyboardOptions =
                        KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions =
                        KeyboardActions(
                            onGo = {
                                if (address.isNotBlank())
                                    web.loadUrl(toUrl(address, savedEngine(context)))
                                focus.clearFocus()
                            }
                        ),
                )
                Box {
                    var menuOpen by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.ArrowDropDown, "Search engine")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        val current = savedEngine(context)
                        Engine.values().forEach { engine ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (engine == current) "✓ ${engine.label}" else engine.label
                                    )
                                },
                                onClick = {
                                    prefs(context).edit().putString("engine", engine.name).apply()
                                    web.loadUrl(engine.home)
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
                IconButton(onClick = { web.reload() }) { Icon(Icons.Default.Refresh, "Reload") }
            }
            if (progress < 100) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            key(web) {
                AndroidView(
                    factory = { web.also { (it.parent as? ViewGroup)?.removeView(it) } },
                    // clipToBounds: stop the WebView from drawing over the address bar
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                )
            }
        }
    }
}
