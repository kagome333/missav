package ws.missav.dl.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

/**
 * タスク一覧を JSON で永続化するだけの軽量ストア。
 */
class DownloadStore(context: Context) {

    private val gson = Gson()
    private val file = File(context.filesDir, "tasks.json")
    private val lock = Any()

    fun load(): MutableList<DownloadTask> = synchronized(lock) {
        if (!file.exists()) return mutableListOf()
        return runCatching {
            val type = object : TypeToken<MutableList<DownloadTask>>() {}.type
            gson.fromJson<MutableList<DownloadTask>>(file.readText(), type) ?: mutableListOf()
        }.getOrDefault(mutableListOf())
    }

    fun save(tasks: List<DownloadTask>) = synchronized(lock) {
        runCatching { file.writeText(gson.toJson(tasks)) }
    }

    fun upsert(task: DownloadTask) {
        val list = load()
        val i = list.indexOfFirst { it.id == task.id }
        if (i >= 0) list[i] = task else list.add(0, task)
        save(list)
    }

    fun get(id: String): DownloadTask? = load().firstOrNull { it.id == id }

    fun remove(id: String) {
        val list = load()
        list.removeAll { it.id == id }
        save(list)
    }
}
