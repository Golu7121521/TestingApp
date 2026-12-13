package com.offlinemusic.player.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.offlinemusic.player.R
import com.offlinemusic.player.data.AlbumArtLoader
import com.offlinemusic.player.data.MusicRepository
import com.offlinemusic.player.databinding.ItemSongBinding
import com.offlinemusic.player.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SongAdapter(
    private val scope: CoroutineScope,
    private val onSongClick: (Song, Int) -> Unit,
    private val onMoreClick: (Song) -> Unit
) : RecyclerView.Adapter<SongAdapter.SongViewHolder>() {

    private var songs: List<Song> = emptyList()
    private var playingSongId: Long = -1L

    fun submitList(newSongs: List<Song>) {
        songs = newSongs
        notifyDataSetChanged()
    }

    fun setPlayingSongId(songId: Long) {
        if (playingSongId != songId) {
            playingSongId = songId
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SongViewHolder {
        val binding = ItemSongBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SongViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SongViewHolder, position: Int) {
        holder.bind(songs[position], position)
    }

    override fun getItemCount(): Int = songs.size

    inner class SongViewHolder(private val binding: ItemSongBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var artJob: Job? = null

        fun bind(song: Song, position: Int) {
            val ctx = binding.root.context
            binding.tvSongTitle.text = song.title
            binding.tvSongSubtitle.text = "${song.artist} • ${song.album}"
            binding.tvDuration.text = MusicRepository.formatDuration(song.duration)

            val isCurrent = song.id == playingSongId
            binding.tvSongTitle.setTextColor(
                ContextCompat.getColor(ctx, if (isCurrent) R.color.accent_primary else R.color.text_primary)
            )
            binding.root.setBackgroundColor(
                ContextCompat.getColor(ctx, if (isCurrent) R.color.surface_highlight else android.R.color.transparent)
            )

            artJob?.cancel()
            val cached = AlbumArtLoader.getCached(song.id)
            if (cached != null) {
                binding.ivAlbumArt.setImageBitmap(cached)
            } else {
                binding.ivAlbumArt.setImageResource(R.drawable.ic_music_note_placeholder)
                artJob = scope.launch {
                    val bmp = AlbumArtLoader.loadArt(ctx, song, 140)
                    if (bmp != null && bindingAdapterPosition == position) {
                        binding.ivAlbumArt.setImageBitmap(bmp)
                    }
                }
            }

            binding.root.setOnClickListener { onSongClick(song, position) }
            binding.btnMore.setOnClickListener { onMoreClick(song) }
        }
    }
}
