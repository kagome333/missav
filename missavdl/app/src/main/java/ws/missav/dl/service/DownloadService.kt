package ws.missav.dl.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import ws.missav.dl.App
import ws.missav.dl.data.TaskStatus
import ws.missav.dl.net.HlsDownloader
import ws.missav.dl.util.TsMuxer
import java.io.File
import java.util.concurrent.TimeUnit

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> intent.getStringExtra(EXTRA_ID)?.let(::start)
            ACTION_CANCEL -> intent.getStringExtra(EXTRA_ID)?.let(::cancel)
        }
        return START_NOT_STICKY
    }

    private fun start(id: String) {
        val store = (application as App).store
        val task = store.get(id) ?: return
        if (task.status == TaskStatus.RUNNING) return

        task.status = TaskStatus.RUNNING
        task.error = null
        store.upsert(task)

        createChannel()
        startForeground(
            NOTIF_ID,
            buildNotification(task.title, "準備中…", 0, true),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        )

        jobs[id] = scope.launch {
            val dir = File(getExternalFilesDir("downloads"), id).apply { mkdirs() }
            val downloader = HlsDownloader(client, dir)
            var lastNotify = 0L

            try {
                val merged = downloader.download(task.streamUrl, task.referer) { done, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastNotify > 500) {
                        lastNotify = now
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        notify(buildNotification(task.title, done.toString() + "/" + total + " セグメント", pct, true))
                    }
                }

                val base = getExternalFilesDir("downloads")!!
                val out = File(base, sanitize(task.title) + ".mp4")
                val ok = TsMuxer.mux(merged, out)

                val latest = store.get(id) ?: return@launch
                if (ok) {
                    merged.delete()
                    latest.status = TaskStatus.DONE
                    latest.filePath = out.absolutePath
                } else {
                    // 結合に失敗した場合は TS のまま残す
                    val tsOut = File(base, sanitize(task.title) + ".ts")
                    merged.copyTo(tsOut, overwrite = true)
                    merged.delete()
                    latest.status = TaskStatus.DONE
                    latest.filePath = tsOut.absolutePath
                }
                store.upsert(latest)
                notify(buildNotification(task.title, "完了", 100, false))
            } catch (t: Throwable) {
                val latest = store.get(id) ?: return@launch
                latest.status = if (downloader.canceled) TaskStatus.CANCELED else TaskStatus.FAILED
                latest.error = t.message
                store.upsert(latest)
                notify(buildNotification(task.title, "失敗: " + t.message, 0, false))
            } finally {
                dir.deleteRecursively()
                jobs.remove(id)
                if (jobs.isEmpty()) stopSelf()
            }
        }
    }

    private fun cancel(id: String) {
        jobs[id]?.cancel()
        jobs.remove(id)
        val store = (application as App).store
        store.get(id)?.let {
            it.status = TaskStatus.CANCELED
            store.upsert(it)
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80).trim().ifEmpty { "video" }

    private fun notify(n: Notification) {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, n)
    }

    private fun buildNotification(title: String, text: String, pct: Int, ongoing: Boolean) =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title.take(50))
            .setContentText(text)
            .setProgress(100, pct, pct == 0)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .build()

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "ダウンロード", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        private const val CHANNEL = "downloads"
        private const val NOTIF_ID = 1001
        const val ACTION_START = "ws.missav.dl.START"
        const val ACTION_CANCEL = "ws.missav.dl.CANCEL"
        const val EXTRA_ID = "id"

        fun start(context: Context, id: String) {
            val i = Intent(context, DownloadService::class.java)
                .setAction(ACTION_START).putExtra(EXTRA_ID, id)
            context.startForegroundService(i)
        }

        fun cancel(context: Context, id: String) {
            val i = Intent(context, DownloadService::class.java)
                .setAction(ACTION_CANCEL).putExtra(EXTRA_ID, id)
            context.startForegroundService(i)
        }
    }
}
