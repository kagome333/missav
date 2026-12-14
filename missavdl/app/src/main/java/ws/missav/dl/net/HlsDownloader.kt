package ws.missav.dl.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HlsDownloader(
    private val client: OkHttpClient,
    private val workDir: File
) {

    @Volatile
    var canceled = false

    private val keyCache = HashMap<String, ByteArray>()

    suspend fun download(
        streamUrl: String,
        referer: String,
        onProgress: (done: Long, total: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {

        workDir.mkdirs()

        var playlistUrl = streamUrl
        var text = fetch(playlistUrl, referer)

        // マスタープレイリストなら最高画質のバリアントを選ぶ
        if (M3u8Parser.isMaster(text)) {
            val base = playlistUrl.toHttpUrl()
            val best = M3u8Parser.parseVariants(text, base).maxByOrNull { it.bandwidth }
                ?: error("バリアントが見つかりません")
            playlistUrl = best.uri
            text = fetch(playlistUrl, referer)
        }

        val base = playlistUrl.toHttpUrl()
        val segments = M3u8Parser.parseMedia(text, base)
        require(segments.isNotEmpty()) { "セグメントが見つかりません" }

        val total = segments.size.toLong()
        var done = 0L
        val sem = Semaphore(4)

        coroutineScope {
            segments.mapIndexed { index, seg ->
                async {
                    sem.withPermit {
                        if (canceled) return@withPermit
                        val file = File(workDir, "seg_%06d.ts".format(index))
                        if (!file.exists() || file.length() == 0L) {
                            val body = fetchBytes(seg.uri, referer)
                            val data = if (seg.keyUri != null) {
                                val key = keyCache.getOrPut(seg.keyUri) { fetchBytes(seg.keyUri, referer) }
                                decrypt(body, key, seg.iv ?: M3u8Parser.sequenceIv(seg.seq))
                            } else body
                            file.writeBytes(data)
                        }
                        synchronized(this@HlsDownloader) {
                            done++
                            onProgress(done, total)
                        }
                    }
                }
            }.awaitAll()
        }

        if (canceled) error("キャンセルされました")

        val merged = File(workDir, "merged.ts")
        merged.outputStream().use { out ->
            for (i in segments.indices) {
                val f = File(workDir, "seg_%06d.ts".format(i))
                if (f.exists()) f.inputStream().use { it.copyTo(out) }
            }
        }
        segments.indices.forEach { File(workDir, "seg_%06d.ts".format(it)).delete() }

        merged
    }

    private fun decrypt(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        if (key.size != 16) return data
        return runCatching {
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            cipher.doFinal(data)
        }.getOrDefault(data)
    }

    private fun fetch(url: String, referer: String): String =
        client.newCall(request(url, referer)).execute().use { res ->
            check(res.isSuccessful) { "HTTP " + res.code + " / " + url }
            res.body?.string() ?: error("空のレスポンス")
        }

    private fun fetchBytes(url: String, referer: String): ByteArray =
        client.newCall(request(url, referer)).execute().use { res ->
            check(res.isSuccessful) { "HTTP " + res.code + " / " + url }
            res.body?.bytes() ?: error("空のレスポンス")
        }

    private fun request(url: String, referer: String) = Request.Builder()
        .url(url)
        .header("User-Agent", UA)
        .header("Referer", referer)
        .header("Origin", "https://missav.ws")
        .header("Accept", "*/*")
        .build()

    companion object {
        const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
