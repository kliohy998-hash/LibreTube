package com.github.libretube.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.github.libretube.R
import com.github.libretube.api.MediaServiceRepository
import com.github.libretube.api.obj.StreamItem
import com.github.libretube.constants.IntentData
import com.github.libretube.databinding.FragmentShortsBinding
import com.github.libretube.databinding.ItemShortBinding
import com.github.libretube.enums.ShareObjectType
import com.github.libretube.extensions.toID
import com.github.libretube.extensions.updateIfChanged
import com.github.libretube.helpers.ImageHelper
import com.github.libretube.helpers.NavigationHelper
import com.github.libretube.helpers.PlayerHelper
import com.github.libretube.helpers.ShareHelper
import com.github.libretube.obj.ShareData
import com.github.libretube.parcelable.PlayerData
import com.github.libretube.ui.adapters.callbacks.DiffUtilItemCallback
import com.github.libretube.ui.models.CommentsViewModel
import com.github.libretube.ui.models.CommonPlayerViewModel
import com.github.libretube.ui.sheets.CommentsSheet
import com.github.libretube.ui.sheets.GifPickerSheet
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * HalisTube Shorts: a real vertical swipe feed.
 *
 * Items come from MediaServiceRepository.getShortsFeed() (local subscription
 * shorts saved on the device plus a real NewPipe search for "#shorts" /
 * "shorts"). Playback uses one shared ExoPlayer attached only to the current
 * page, fetching the real stream info for that video (HLS or a generated DASH
 * manifest, the same sources the main player can use; the "Watch full" button
 * opens the complete player). If a stream cannot be played inline, the
 * thumbnail stays with an error note instead of a fake player.
 */
class ShortsFragment : Fragment(R.layout.fragment_shorts) {
    private var _binding: FragmentShortsBinding? = null
    private val binding get() = _binding!!

    private val commentsViewModel: CommentsViewModel by activityViewModels()
    private val commonPlayerViewModel: CommonPlayerViewModel by activityViewModels()

    private var adapter: ShortsAdapter? = null
    private var exoPlayer: ExoPlayer? = null
    private var loadJob: Job? = null
    private var items: List<StreamItem> = emptyList()
    private var currentPosition = -1

    private val playerListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            if (currentPosition >= 0) {
                adapter?.showErrorAt(currentPosition, getString(R.string.shorts_play_error))
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentShortsBinding.bind(view)

        val shortsAdapter = ShortsAdapter(
            onComments = { item -> openComments(item) },
            onShare = { item -> shareItem(item) },
            onFull = { item ->
                exoPlayer?.pause()
                NavigationHelper.navigateVideo(
                    requireContext(),
                    PlayerData(item.url.orEmpty().toID())
                )
            },
            onChannel = { item ->
                exoPlayer?.pause()
                NavigationHelper.navigateChannel(requireContext(), item.uploaderUrl)
            }
        )
        adapter = shortsAdapter
        binding.pager.adapter = shortsAdapter
        binding.pager.orientation = ViewPager2.ORIENTATION_VERTICAL
        binding.pager.offscreenPageLimit = 1
        binding.pager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    currentPosition = position
                    playAt(position)
                }
            }
        )

        binding.gifButton.setOnClickListener {
            exoPlayer?.pause()
            GifPickerSheet().show(childFragmentManager, GifPickerSheet::class.java.name)
        }
        binding.retryButton.setOnClickListener { loadFeed() }

        // links tapped inside the comments sheet are forwarded here
        childFragmentManager.setFragmentResultListener(
            CommentsSheet.HANDLE_LINK_REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            bundle.getString(IntentData.url)?.let { url ->
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                }
            }
        }

        loadFeed()
    }

    private fun loadFeed() {
        binding.progress.isVisible = true
        binding.emptyState.isGone = true
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    MediaServiceRepository.instance.getShortsFeed()
                }
            }
            if (!isAdded) return@launch
            binding.progress.isGone = true
            val loaded = result.getOrDefault(emptyList())
            items = loaded
            if (loaded.isEmpty()) {
                binding.emptyState.isVisible = true
                exoPlayer?.pause()
                return@launch
            }
            adapter?.submitList(loaded) {
                if (isAdded) {
                    binding.pager.setCurrentItem(0, false)
                    currentPosition = 0
                    playAt(0)
                }
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val player = PlayerHelper.createPlayer(
            requireContext(),
            DefaultTrackSelector(requireContext())
        )
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.addListener(playerListener)
        exoPlayer = player
        return player
    }

    private fun playAt(position: Int) {
        val item = items.getOrNull(position) ?: return
        val player = ensurePlayer()
        player.pause()
        player.clearMediaItems()
        adapter?.showLoadingAt(position, true)
        adapter?.attachPlayerAt(position, player)

        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val videoId = item.url.orEmpty().toID()
            val streams = runCatching {
                withContext(Dispatchers.IO) {
                    MediaServiceRepository.instance.getStreams(videoId)
                }
            }.getOrNull()
            if (!isAdded || currentPosition != position) return@launch
            if (streams == null) {
                adapter?.showErrorAt(position, getString(R.string.shorts_play_error))
                return@launch
            }
            try {
                val mediaItem = if (!streams.hls.isNullOrBlank() && streams.isLive) {
                    MediaItem.Builder()
                        .setUri(streams.hls)
                        .setMimeType(MimeTypes.APPLICATION_M3U8)
                        .build()
                } else {
                    val dashUri = PlayerHelper.createDashSource(
                        streams.copy(
                            videoStreams = streams.videoStreams.filter {
                                it.url?.startsWith("sabr://") != true
                            }
                        ),
                        requireContext()
                    )
                    MediaItem.Builder()
                        .setUri(dashUri)
                        .setMimeType(MimeTypes.APPLICATION_MPD)
                        .build()
                }
                player.setMediaItem(mediaItem)
                player.repeatMode = Player.REPEAT_MODE_ONE
                player.playWhenReady = true
                player.prepare()
                adapter?.showLoadingAt(position, false)
            } catch (e: Exception) {
                adapter?.showErrorAt(position, getString(R.string.shorts_play_error))
            }
        }
    }

    private fun openComments(item: StreamItem) {
        exoPlayer?.pause()
        val videoId = item.url.orEmpty().toID()
        // give the comments sheet most of the screen above the short
        commonPlayerViewModel.maxSheetHeightPx =
            (resources.displayMetrics.heightPixels * 0.85).toInt()
        commentsViewModel.videoIdLiveData.updateIfChanged(videoId)
        CommentsSheet()
            .apply {
                arguments = bundleOf(IntentData.channelAvatar to item.uploaderAvatar)
            }
            .show(childFragmentManager)
    }

    private fun shareItem(item: StreamItem) {
        ShareHelper.shareLink(
            childFragmentManager,
            requireContext(),
            item.url.orEmpty().toID(),
            ShareObjectType.VIDEO,
            ShareData(
                title = item.title,
                previewImageUrl = item.thumbnail
            )
        )
    }

    override fun onPause() {
        super.onPause()
        exoPlayer?.pause()
    }

    override fun onResume() {
        super.onResume()
        exoPlayer?.playWhenReady = exoPlayer?.mediaItemCount?.let { it > 0 } ?: false
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        adapter?.detachPlayer()
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
        adapter = null
        items = emptyList()
        currentPosition = -1
        _binding = null
        super.onDestroyView()
    }
}

class ShortsAdapter(
    private val onComments: (StreamItem) -> Unit,
    private val onShare: (StreamItem) -> Unit,
    private val onFull: (StreamItem) -> Unit,
    private val onChannel: (StreamItem) -> Unit
) : androidx.recyclerview.widget.ListAdapter<StreamItem, ShortsAdapter.ShortHolder>(
    DiffUtilItemCallback()
) {
    private var recyclerView: RecyclerView? = null
    private var sharedPlayer: ExoPlayer? = null
    private var attachedHolder: ShortHolder? = null
    private var attachedPosition = -1

    override fun onAttachedToRecyclerView(recyclerView: RecyclerView) {
        this.recyclerView = recyclerView
    }

    override fun onDetachedFromRecyclerView(recyclerView: RecyclerView) {
        this.recyclerView = null
    }

    inner class ShortHolder(val binding: ItemShortBinding) :
        RecyclerView.ViewHolder(binding.root) {
        init {
            binding.commentsButton.setOnClickListener {
                val item = currentItemOrNull() ?: return@setOnClickListener
                onComments(item)
            }
            binding.shareButton.setOnClickListener {
                val item = currentItemOrNull() ?: return@setOnClickListener
                onShare(item)
            }
            binding.fullButton.setOnClickListener {
                val item = currentItemOrNull() ?: return@setOnClickListener
                onFull(item)
            }
            val channelClick = View.OnClickListener {
                val item = currentItemOrNull() ?: return@OnClickListener
                onChannel(item)
            }
            binding.channelName.setOnClickListener(channelClick)
            binding.uploaderAvatar.setOnClickListener(channelClick)
        }

        private fun currentItemOrNull(): StreamItem? {
            val pos = bindingAdapterPosition
            return if (pos == RecyclerView.NO_POSITION) null else getItem(pos)
        }
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ShortHolder {
        val binding = ItemShortBinding.inflate(
            android.view.LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ShortHolder(binding)
    }

    override fun onBindViewHolder(holder: ShortHolder, position: Int) {
        val item = getItem(position)
        holder.binding.apply {
            title.text = item.title.orEmpty()
            channelName.text = item.uploaderName.orEmpty()
            ImageHelper.loadImage(item.thumbnail, thumbnail)
            if (!item.uploaderAvatar.isNullOrEmpty()) {
                ImageHelper.loadImage(item.uploaderAvatar, uploaderAvatar, true)
            }
            // a recycled holder must not keep showing a previous short's player
            if (holder === attachedHolder && sharedPlayer != null) {
                playerView.player = sharedPlayer
                playerView.isVisible = true
                thumbnail.isGone = true
            } else {
                playerView.player = null
                playerView.isGone = true
                thumbnail.isVisible = true
            }
            loading.isGone = true
            errorText.isGone = true
        }
    }

    private fun holderAt(position: Int): ShortHolder? =
        recyclerView?.findViewHolderForAdapterPosition(position) as? ShortHolder

    fun attachPlayerAt(position: Int, player: ExoPlayer) {
        detachPlayer()
        sharedPlayer = player
        val holder = holderAt(position) ?: return
        attachedHolder = holder
        attachedPosition = position
        holder.binding.apply {
            playerView.player = player
            playerView.isVisible = true
            thumbnail.isGone = true
            errorText.isGone = true
        }
    }

    fun detachPlayer() {
        attachedHolder?.binding?.apply {
            playerView.player = null
            playerView.isGone = true
            thumbnail.isVisible = true
        }
        attachedHolder = null
        attachedPosition = -1
    }

    fun showLoadingAt(position: Int, show: Boolean) {
        holderAt(position)?.binding?.loading?.isVisible = show
    }

    fun showErrorAt(position: Int, message: String) {
        val holder = holderAt(position) ?: return
        holder.binding.apply {
            loading.isGone = true
            if (holder === attachedHolder) {
                playerView.player = null
                playerView.isGone = true
                thumbnail.isVisible = true
                attachedHolder = null
                attachedPosition = -1
            }
            errorText.text = message
            errorText.isVisible = true
        }
    }
}
