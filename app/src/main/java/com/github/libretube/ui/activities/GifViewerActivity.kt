package com.github.libretube.ui.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isGone
import com.github.libretube.constants.IntentData
import com.github.libretube.databinding.ActivityGifViewerBinding
import com.github.libretube.helpers.ImageHelper

/**
 * Full-screen animated GIF viewer. The image is loaded into an ImageView with
 * Coil's GIF decoder (registered in ImageHelper), so the GIF really animates
 * instead of showing only the first frame.
 */
class GifViewerActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityGifViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val url = intent.getStringExtra(IntentData.url).orEmpty()
        if (url.isNotEmpty()) {
            ImageHelper.loadAnimatedImage(url, binding.gifFull) {
                binding.gifProgress.isGone = true
            }
        } else {
            binding.gifProgress.isGone = true
        }
    }
}
