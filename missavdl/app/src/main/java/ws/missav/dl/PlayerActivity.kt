package ws.missav.dl

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class PlayerActivity : ComponentActivity() {

    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra("path") ?: return finish()

        setContent {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).also { view ->
                        player = ExoPlayer.Builder(ctx).build().apply {
                            setMediaItem(MediaItem.fromUri("file://" + path))
                            prepare()
                            playWhenReady = true
                        }
                        view.player = player
                    }
                }
            )
        }
    }

    override fun onDestroy() {
        player?.release()
        super.onDestroy()
    }
}
