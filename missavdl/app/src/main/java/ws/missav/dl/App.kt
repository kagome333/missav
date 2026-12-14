package ws.missav.dl

import android.app.Application
import ws.missav.dl.data.DownloadStore

class App : Application() {
    val store: DownloadStore by lazy { DownloadStore(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
