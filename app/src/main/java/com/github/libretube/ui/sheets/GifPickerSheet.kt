package com.github.libretube.ui.sheets

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.libretube.R
import com.github.libretube.databinding.ItemGifBinding
import com.github.libretube.databinding.SheetGifPickerBinding
import com.github.libretube.helpers.ImageHelper
import com.github.libretube.ui.activities.GifViewerActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Real GIF browser for HalisTube.
 *
 * Source: the Wikimedia Commons API (commons.wikimedia.org), which is free
 * and needs no API key. Results are filtered to files whose MIME type really
 * is image/gif, thumbnails are loaded with Coil's GIF decoder so they animate,
 * tapping opens the animated GIF full-screen, and a long-press shares the GIF
 * link through the Android chooser. No Tenor/Giphy key is embedded anywhere.
 */
class GifPickerSheet : ExpandedBottomSheet(R.layout.sheet_gif_picker) {
    private var _binding: SheetGifPickerBinding? = null
    private val binding get() = _binding!!

    private val gifAdapter = GifAdapter(
        onClick = { url ->
            val intent = Intent(requireContext(), GifViewerActivity::class.java)
            intent.putExtra("url", url)
            startActivity(intent)
        },
        onLongClick = { url ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            startActivity(Intent.createChooser(sendIntent, getString(R.string.gif_title)))
            true
        }
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = SheetGifPickerBinding.bind(view)

        binding.gifRV.adapter = gifAdapter
        binding.gifRV.layoutManager = GridLayoutManager(requireContext(), 3)

        binding.gifSearchButton.setOnClickListener {
            val query = binding.gifQuery.text.toString().trim()
            searchGifs(query.ifEmpty { "funny cat" })
        }
        binding.gifQuery.setOnEditorActionListener { _, _, _ ->
            binding.gifSearchButton.performClick()
            true
        }

        searchGifs("funny cat")
    }

    private fun searchGifs(query: String) {
        binding.gifProgress.isVisible = true
        binding.gifEmpty.isGone = true
        lifecycleScope.launch {
            val results = withContext(Dispatchers.IO) {
                runCatching { fetchGifsFromCommons(query) }.getOrDefault(emptyList())
            }
            if (!isAdded) return@launch
            binding.gifProgress.isGone = true
            gifAdapter.submitList(results)
            binding.gifEmpty.isVisible = results.isEmpty()
        }
    }

    private fun fetchGifsFromCommons(query: String): List<GifItem> {
        val searchTerm = URLEncoder.encode("$query filetype:bitmap", "UTF-8")
        val apiUrl = "https://commons.wikimedia.org/w/api.php" +
            "?action=query&format=json&generator=search" +
            "&gsrsearch=$searchTerm&gsrnamespace=6&gsrlimit=30" +
            "&prop=imageinfo&iiprop=url%7Cmime&iiurlwidth=400"
        val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HalisTube/1.1.0 (Android; Wikimedia Commons GIF search)")
        }
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()

        val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages")
            ?: return emptyList()
        val urls = mutableListOf<GifItem>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val page = pages.optJSONObject(keys.next()) ?: continue
            val infoArray = page.optJSONArray("imageinfo") ?: continue
            val info = infoArray.optJSONObject(0) ?: continue
            if (info.optString("mime") != "image/gif") continue
            val thumb = info.optString("thumburl")
            val full = info.optString("url")
            // thumbnail (animated) for the grid; the full GIF opens on tap
            if (full.isNotEmpty()) urls.add(GifItem(thumb.ifEmpty { full }, full))
        }
        return urls
    }

    override fun onStart() {
        super.onStart()
        expand()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}

data class GifItem(val thumbnailUrl: String, val fullUrl: String)

private class GifAdapter(
    private val onClick: (String) -> Unit,
    private val onLongClick: (String) -> Boolean
) : androidx.recyclerview.widget.ListAdapter<GifItem, GifAdapter.GifHolder>(DiffUtilItemCallbackSimple()) {

    inner class GifHolder(val binding: ItemGifBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): GifHolder {
        val binding = ItemGifBinding.inflate(
            android.view.LayoutInflater.from(parent.context),
            parent,
            false
        )
        return GifHolder(binding)
    }

    override fun onBindViewHolder(holder: GifHolder, position: Int) {
        val item = getItem(position)
        ImageHelper.loadAnimatedImage(item.thumbnailUrl, holder.binding.gifImage)
        holder.binding.gifImage.setOnClickListener { onClick(item.fullUrl) }
        holder.binding.gifImage.setOnLongClickListener { onLongClick(item.fullUrl) }
    }
}

private class DiffUtilItemCallbackSimple :
    androidx.recyclerview.widget.DiffUtil.ItemCallback<GifItem>() {
    override fun areItemsTheSame(oldItem: GifItem, newItem: GifItem) = oldItem.fullUrl == newItem.fullUrl
    override fun areContentsTheSame(oldItem: GifItem, newItem: GifItem) = oldItem == newItem
}
