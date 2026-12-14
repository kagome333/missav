package ws.missav.dl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import ws.missav.dl.data.DownloadTask
import ws.missav.dl.data.TaskStatus

@Composable
fun DownloadListScreen(
    tasks: List<DownloadTask>,
    onCancel: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
    onOpen: (DownloadTask) -> Unit
) {
    if (tasks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("ダウンロードはまだありません")
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        items(tasks, key = { it.id }) { task ->
            Row(Modifier.fillMaxWidth().padding(12.dp)) {
                AsyncImage(
                    model = task.thumbUrl,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp, 48.dp)
                )
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    when (task.status) {
                        TaskStatus.RUNNING -> {
                            LinearProgressIndicator(
                                progress = { task.progress },
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            )
                            Text((task.progress * 100).toInt().toString() + "%", Modifier.padding(top = 2.dp))
                        }
                        TaskStatus.QUEUED -> Text("待機中")
                        TaskStatus.DONE -> Text("完了")
                        TaskStatus.FAILED -> Text("失敗: " + task.error.orEmpty())
                        TaskStatus.CANCELED -> Text("キャンセル済み")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        when (task.status) {
                            TaskStatus.RUNNING, TaskStatus.QUEUED ->
                                TextButton(onClick = { onCancel(task.id) }) { Text("キャンセル") }
                            TaskStatus.DONE ->
                                TextButton(onClick = { onOpen(task) }) { Text("再生") }
                            else ->
                                TextButton(onClick = { onRetry(task.id) }) { Text("再試行") }
                        }
                        TextButton(onClick = { onDelete(task.id) }) { Text("削除") }
                    }
                }
            }
        }
    }
}
