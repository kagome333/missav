package ws.missav.dl.data

enum class TaskStatus { QUEUED, RUNNING, DONE, FAILED, CANCELED }

data class DownloadTask(
    val id: String,
    val title: String,
    val pageUrl: String,
    val streamUrl: String,
    val thumbUrl: String?,
    val referer: String = "https://missav.ws/",
    var status: TaskStatus = TaskStatus.QUEUED,
    var bytesDone: Long = 0L,
    var bytesTotal: Long = 0L,
    var filePath: String? = null,
    var error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (bytesTotal <= 0L) 0f else (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f)
}
