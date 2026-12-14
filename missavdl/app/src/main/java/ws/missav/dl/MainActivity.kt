package ws.missav.dl

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import ws.missav.dl.data.DownloadTask
import ws.missav.dl.service.DownloadService
import ws.missav.dl.ui.BrowserScreen
import ws.missav.dl.ui.DownloadListScreen
import java.io.File
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val store = (application as App).store

        setContent {
            var tab by remember { mutableStateOf(0) }
            var tasks by remember { mutableStateOf(store.load()) }

            LaunchedEffect(tab) {
                while (true) {
                    tasks = store.load()
                    delay(800)
                }
            }

            Scaffold(
                containerColor = Color(0xFF101014),
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF18181E)) {
                        NavigationBarItem(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            icon = { Icon(Icons.Default.Language, null) },
                            label = { Text("ブラウザ") }
                        )
                        NavigationBarItem(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            icon = { Icon(Icons.Default.Download, null) },
                            label = { Text("ダウンロード") }
                        )
                    }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (tab) {
                        0 -> BrowserScreen { title, pageUrl, streamUrl, thumb ->
                            val task = DownloadTask(
                                id = UUID.randomUUID().toString(),
                                title = title,
                                pageUrl = pageUrl,
                                streamUrl = streamUrl,
                                thumbUrl = thumb
                            )
                            store.upsert(task)
                            DownloadService.start(this@MainActivity, task.id)
                            tab = 1
                        }

                        1 -> DownloadListScreen(
                            tasks = tasks,
                            onCancel = { DownloadService.cancel(this@MainActivity, it) },
                            onRetry = { DownloadService.start(this@MainActivity, it) },
                            onDelete = { id ->
                                tasks.firstOrNull { it.id == id }?.filePath?.let {
                                    runCatching { File(it).delete() }
                                }
                                store.remove(id)
                                tasks = store.load()
                            },
                            onOpen = { task ->
                                task.filePath?.let { path ->
                                    startActivity(
                                        Intent(this@MainActivity, PlayerActivity::class.java)
                                            .putExtra("path", path)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
