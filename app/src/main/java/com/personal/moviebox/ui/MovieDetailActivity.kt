package com.personal.moviebox.ui

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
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

        // Stream Movie button -> fetches streams via Euthopiar-style Stremio Addon Engine
        binding.btnStreamMovie.setOnClickListener {
            fetchAndPickStream(movie, forDownload = false)
        }

        // Download button -> picks a direct stream if available, or downloads poster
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
        Toast.makeText(this, "Fetching streams...", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            val streams = StreamAddonEngine.fetchStreamsForMovie(this@MovieDetailActivity, movie.imdbId)
            if (streams.isEmpty()) {
                Toast.makeText(
                    this@MovieDetailActivity,
                    "No streams found. Add a Stremio addon URL from Home -> Addons.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            val labels = streams.map { "${it.name}\n${it.title}" }.toTypedArray()
            AlertDialog.Builder(this@MovieDetailActivity)
                .setTitle(if (forDownload) "Select Stream to Download" else "Select Stream to Play")
                .setItems(labels) { _, which ->
                    val chosen = streams[which]
                    if (forDownload) {
                        DownloadTracker.startDownload(this@MovieDetailActivity, movie, chosen.url, chosen.headers)
                        Toast.makeText(
                            this@MovieDetailActivity,
                            "Downloading ${movie.title}...",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        openPlayer(movie.title, chosen)
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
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
