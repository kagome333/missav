package ws.missav.dl.util

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** MPEG-TS を MP4 に再格納する。失敗したら false。 */
object TsMuxer {

    fun mux(ts: File, out: File): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        return try {
            extractor = MediaExtractor().apply { setDataSource(ts.absolutePath) }
            muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val map = HashMap<Int, Int>()
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    map[i] = muxer.addTrack(fmt)
                    extractor.selectTrack(i)
                }
            }
            if (map.isEmpty()) return false

            muxer.start()

            val buf = ByteBuffer.allocate(1 shl 20)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val size = extractor.readSampleData(buf, 0)
                if (size < 0) break
                val outTrack = map[extractor.sampleTrackIndex]
                if (outTrack == null) {
                    extractor.advance()
                    continue
                }

                info.offset = 0
                info.size = size
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0)
                    MediaCodec.BUFFER_FLAG_KEY_FRAME else 0

                muxer.writeSampleData(outTrack, buf, info)
                extractor.advance()
            }

            muxer.stop()
            true
        } catch (t: Throwable) {
            runCatching { out.delete() }
            false
        } finally {
            runCatching { extractor?.release() }
            runCatching { muxer?.release() }
        }
    }
}
