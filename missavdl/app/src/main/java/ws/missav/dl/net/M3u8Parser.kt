package ws.missav.dl.net

import okhttp3.HttpUrl

data class Variant(val bandwidth: Long, val uri: String)
data class Segment(val uri: String, val keyUri: String?, val iv: ByteArray?, val seq: Long)

object M3u8Parser {

    fun isMaster(text: String) = text.contains("#EXT-X-STREAM-INF")

    /** マスタープレイリストから帯域と URL の組を取り出す。 */
    fun parseVariants(text: String, base: HttpUrl): List<Variant> {
        val out = mutableListOf<Variant>()
        var pending: Long? = null

        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                pending = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            } else if (line.isNotEmpty() && !line.startsWith("#") && pending != null) {
                base.resolve(line)?.let { out.add(Variant(pending!!, it.toString())) }
                pending = null
            }
        }
        return out
    }

    /** メディアプレイリストからセグメントと鍵情報を取り出す。 */
    fun parseMedia(text: String, base: HttpUrl): List<Segment> {
        val out = mutableListOf<Segment>()
        var keyUri: String? = null
        var iv: ByteArray? = null
        var seq = 0L
        var expect = false

        for (raw in text.lines()) {
            val line = raw.trim()

            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") ->
                    seq = line.substringAfter(':').trim().toLongOrNull() ?: 0L

                line.startsWith("#EXT-X-KEY:") -> {
                    val method = Regex("METHOD=([A-Za-z0-9-]+)").find(line)?.groupValues?.get(1)
                    if (method == null || method == "NONE") {
                        keyUri = null
                        iv = null
                    } else {
                        keyUri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                            ?.let { base.resolve(it)?.toString() }
                        iv = Regex("IV=0x([0-9a-fA-F]+)").find(line)?.groupValues?.get(1)
                            ?.let { hex -> hexToBytes(hex.padStart(32, '0').takeLast(32)) }
                    }
                }

                line.startsWith("#EXTINF:") -> expect = true

                line.isEmpty() || line.startsWith("#") -> Unit

                expect -> {
                    base.resolve(line)?.let { out.add(Segment(it.toString(), keyUri, iv, seq + out.size)) }
                    expect = false
                }
            }
        }
        return out
    }

    fun hexToBytes(hex: String): ByteArray =
        ByteArray(hex.length / 2) { i ->
            ((Character.digit(hex[i * 2], 16) shl 4) or Character.digit(hex[i * 2 + 1], 16)).toByte()
        }

    fun sequenceIv(seq: Long): ByteArray {
        val iv = ByteArray(16)
        var v = seq
        for (i in 15 downTo 0) {
            iv[i] = (v and 0xFF).toByte()
            v = v shr 8
        }
        return iv
    }
}
