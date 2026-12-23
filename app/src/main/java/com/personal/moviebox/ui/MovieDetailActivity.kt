package com.personal.moviebox.ui

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.personal.moviebox.R
import com.personal.moviebox.api.StreamAddonEngine
import com.personal.moviebox.api.TmdbCatalogApi
import com.personal.moviebox.databinding.ActivityMovieDetailBinding
import com.personal.moviebox.model.Movie
import com.personal.moviebox.model.StreamSource
import com.personal.moviebox.storage.DownloadTracker
import com.personal.moviebox.storage.PlaylistManager
import kotlinx.coroutines.launch

class MovieDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MOVIE_ID = "extra_movie_id"
    }

    private lateinit var binding: ActivityMovieDetailBinding
    private var currentMovie: Movie? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMovieDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        val movieId = intent.getStringExtra(EXTRA_MOVIE_ID)
        if (movieId.isNullOrEmpty()) {
            Toast.makeText(this, "Movie not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadMovieDetails(movieId)
    }

    private fun loadMovieDetails(movieId: String) {
        binding.progressDetail.visibility = View.VISIBLE
        binding.contentDetail.visibility = View.GONE

        lifecycleScope.launch {
            val movie = TmdbCatalogApi.getMovieDetails(movieId)
            binding.progressDetail.visibility = View.GONE

            if (movie == null) {
                Toast.makeText(this@MovieDetailActivity, "Failed to load movie details", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }

            currentMovie = movie
            binding.contentDetail.visibility = View.VISIBLE
            setupUi(movie)
        }
    }

    private fun setupUi(movie: Movie) {
        binding.tvDetailTitle.text = movie.title
        binding.tvDetailMeta.text = "${movie.year}  •  ${movie.genre}  •  ${movie.duration}  •  ★ ${movie.rating}"
        binding.tvDetailDescription.text = movie.description

        Glide.with(this)
            .load(movie.posterUrl)
            .placeholder(R.drawable.ic_placeholder)
            .centerCrop()
            .into(binding.ivDetailPoster)

        updatePlaylistButton(movie.id)

        binding.btnStreamMovie.setOnClickListener {
            fetchAndPickStream(movie, forDownload = false)
        }

        binding.btnDownloadMovie.setOnClickListener {
            fetchAndPickStream(movie, forDownload = true)
        }

        if (movie.trailerKey.isNotEmpty()) {
            binding.btnWatchTrailer.visibility = View.VISIBLE
            binding.btnWatchTrailer.setOnClickListener {
                val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${movie.trailerKey}"))
                startActivity(ytIntent)
            }
        } else {
            binding.btnWatchTrailer.visibility = View.GONE
        }

        binding.btnAddToPlaylist.setOnClickListener {
            val added = PlaylistManager.togglePlaylist(this, movie)
            updatePlaylistButton(movie.id)
            val msg = if (added) "Added to Playlist" else "Removed from Playlist"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        binding.btnShareMovie.setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Check out ${movie.title} (${movie.year}) on TMDB: https://www.themoviedb.org/movie/${movie.id}")
            }
            startActivity(Intent.createChooser(shareIntent, "Share Movie"))
        }
    }

    private fun fetchAndPickStream(movie: Movie, forDownload: Boolean) {
        Toast.makeText(this, "Fetching available qualities & languages...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val streams = StreamAddonEngine.fetchStreamsForMovie(this@MovieDetailActivity, movie.imdbId)
            if (streams.isEmpty()) {
                Toast.makeText(
                    this@MovieDetailActivity,
                    "No streams found. Go to Home -> Plugins to sync a repository or enable P2P.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }
            showQualityAndLanguagePicker(movie, streams, forDownload)
        }
    }

    private fun showQualityAndLanguagePicker(
        movie: Movie,
        allStreams: List<StreamSource>,
        forDownload: Boolean
    ) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 24, 36, 16)
        }

        val qualities = listOf("All") + allStreams.map { it.quality }.distinct()
        val languages = listOf("All") + allStreams.map { it.language }.distinct()

        var selectedQuality = "All"
        var selectedLanguage = "All"
        var filteredStreams = allStreams

        val listView = ListView(this)
        val listAdapter = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, mutableListOf())
        listView.adapter = listAdapter

        fun refreshList() {
            filteredStreams = allStreams.filter { s ->
                (selectedQuality == "All" || s.quality == selectedQuality) &&
                (selectedLanguage == "All" || s.language == selectedLanguage)
            }
            val labels = filteredStreams.map { s ->
                val p2pTag = if (s.isP2p) (if (s.seeders > 0) " [P2P • ${s.seeders} peers]" else " [P2P Torrent]") else ""
                "[${s.quality} | ${s.language}]$p2pTag\n${s.name} — ${s.title}"
            }
            listAdapter.clear()
            listAdapter.addAll(labels)
            listAdapter.notifyDataSetChanged()
        }

        // Quality filter row
        val tvQuality = TextView(this).apply { text = "Video Quality:" }
        container.addView(tvQuality)

        val qualityScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val qualityGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        qualities.forEachIndexed { idx, q ->
            val chip = Chip(this).apply {
                text = q
                isCheckable = true
                isChecked = (idx == 0)
                setOnClickListener {
                    selectedQuality = q
                    refreshList()
                }
            }
            qualityGroup.addView(chip)
        }
        qualityScroll.addView(qualityGroup)
        container.addView(qualityScroll)

        // Language filter row
        val tvLang = TextView(this).apply {
            text = "Audio Language:"
            setPadding(0, 12, 0, 0)
        }
        container.addView(tvLang)

        val langScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val langGroup = ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        languages.forEachIndexed { idx, lang ->
            val chip = Chip(this).apply {
                text = lang
                isCheckable = true
                isChecked = (idx == 0)
                setOnClickListener {
                    selectedLanguage = lang
                    refreshList()
                }
            }
            langGroup.addView(chip)
        }
        langScroll.addView(langGroup)
        container.addView(langScroll)

        container.addView(listView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 650
        ))

        refreshList()

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (forDownload) "Select Quality & Language to Download" else "Select Quality & Language to Stream")
            .setView(container)
            .setNegativeButton("Cancel", null)
            .create()

        listView.setOnItemClickListener { _, _, position, _ ->
            if (position !in filteredStreams.indices) return@setOnItemClickListener
            val chosen = filteredStreams[position]
            dialog.dismiss()

            if (chosen.isP2p && chosen.magnetUrl.isNotEmpty()) {
                val intent = Intent(this, PlayerActivity::class.java).apply {
                    putExtra(PlayerActivity.EXTRA_TITLE, "${movie.title} (${chosen.quality} • P2P)")
                    putExtra(PlayerActivity.EXTRA_MAGNET_URL, chosen.magnetUrl)
                    putExtra(PlayerActivity.EXTRA_FILE_IDX, chosen.fileIdx)
                    putExtra(PlayerActivity.EXTRA_HEADERS, chosen.headers)
                }
                startActivity(intent)
            } else if (forDownload) {
                DownloadTracker.startDownload(this, movie, chosen.url, chosen.headers)
                Toast.makeText(this, "Downloading ${movie.title} (${chosen.quality})...", Toast.LENGTH_LONG).show()
            } else {
                openPlayer("${movie.title} (${chosen.quality})", chosen)
            }
        }

        dialog.show()
    }

    private fun openPlayer(title: String, stream: StreamSource) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_TITLE, title)
            putExtra(PlayerActivity.EXTRA_STREAM_URL, stream.url)
            putExtra(PlayerActivity.EXTRA_HEADERS, stream.headers)
        }
        startActivity(intent)
    }

    private fun updatePlaylistButton(movieId: String) {
        val inPlaylist = PlaylistManager.isInPlaylist(this, movieId)
        binding.btnAddToPlaylist.text = if (inPlaylist) "In Playlist ✓" else "+ Add to Playlist"
    }
}
