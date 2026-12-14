package ws.missav.dl.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ws.missav.dl.net.HlsDownloader
import ws.missav.dl.net.MissAvResolver

const val HOME_URL = "https://missav.ws/ja"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    onDownload: (title: String, pageUrl: String, streamUrl: String, thumb: String?) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var detected by remember { mutableStateOf<String?>(null) }
    var pageUrl by remember { mutableStateOf(HOME_URL) }
    var pageTitle by remember { mutableStateOf("") }
    var showDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = webView?.canGoBack() == true) { webView?.goBack() }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = HlsDownloader.UA
                    settings.mediaPlaybackRequiresUserGesture = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            val url = request.url.toString()
                            if (MissAvResolver.isStreamUrl(url)) detected = url
                            return null
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            url?.let { pageUrl = it }
                            detected = null
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageTitle = view?.title.orEmpty()
                        }
                    }
                    loadUrl(HOME_URL)
                    webView = this
                }
            }
        )

        if (detected != null) {
            ExtendedFloatingActionButton(
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                onClick = { showDialog = true },
                icon = { Icon(Icons.Default.Download, null) },
                text = { Text("ダウンロード") }
            )
        }
    }

    if (showDialog && detected != null) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("ダウンロードしますか？") },
            text = {
                Text(
                    pageTitle.ifBlank { "このページの動画" } +
                        "\n\n最高画質のバリアントを自動選択します。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    val thumb = Regex("/([a-z0-9-]+)$").find(pageUrl)?.groupValues?.get(1)
                        ?.let { "https://d.surrit.com/" + it + "/cover-t.jpg" }
                    onDownload(pageTitle.ifBlank { "video" }, pageUrl, detected!!, thumb)
                }) { Text("開始") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("キャンセル") }
            }
        )
    }
}
