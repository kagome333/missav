package ws.missav.dl.net

/** m3u8 URL やページ HTML から surrit の UUID を取り出す。 */
object MissAvResolver {

    private val uuidInUrl = Regex("([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})")
    private val uuidInHtml = Regex("c\\.surrit\\.com/([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})")

    fun uuidFromStreamUrl(url: String): String? = uuidInUrl.find(url)?.groupValues?.get(1)

    /** ページ HTML から UUID を拾ってマスタープレイリスト URL を作る。 */
    fun playlistFromHtml(html: String): String? {
        val uuid = uuidInHtml.find(html)?.groupValues?.get(1) ?: return null
        return "https://c.surrit.com/$uuid/playlist.m3u8"
    }

    fun isStreamUrl(url: String): Boolean =
        url.contains(".m3u8") && url.contains("surrit.com")
}
