package com.personal.moviebox.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.personal.moviebox.R
import com.personal.moviebox.api.LocalMovieApi
import com.personal.moviebox.databinding.ActivityMovieDetailBinding
import com.personal.moviebox.model.Movie
import com.personal.moviebox.storage.DownloadTracker
import com.personal.moviebox.storage.PlaylistManager

class MovieDetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MOVIE_ID = "extra_movie_id"
    }

    private lateinit var binding: ActivityMovieDetailBinding
    private lateinit var movie: Movie

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMovieDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val movieId = intent.getStringExtra(EXTRA_MOVIE_ID)
        val foundMovie = movieId?.let { LocalMovieApi.getMovieById(it) }

        if (foundMovie == null) {
            Toast.makeText(this, "Movie not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        movie = foundMovie
        setupUi()
    }

    private fun setupUi() {
        binding.btnBack.setOnClickListener { finish() }

        binding.tvDetailTitle.text = movie.title
        binding.tvDetailMeta.text = "${movie.year}  •  ${movie.genre}  •  ${movie.duration}  •  ★ ${movie.rating}"
        binding.tvDetailDescription.text = movie.description

        Glide.with(this)
            .load(movie.posterUrl)
            .placeholder(R.drawable.ic_placeholder)
            .centerCrop()
            .into(binding.ivDetailPoster)

        updatePlaylistButton()

        binding.btnDownloadMovie.setOnClickListener {
            DownloadTracker.startDownload(this, movie)
            Toast.makeText(
                this,
                "Downloading ${movie.title}... Check your notification bar.",
                Toast.LENGTH_LONG
            ).show()
        }

        binding.btnAddToPlaylist.setOnClickListener {
            val added = PlaylistManager.togglePlaylist(this, movie.id)
            updatePlaylistButton()
            val msg = if (added) "Added to Playlist" else "Removed from Playlist"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        binding.btnShareMovie.setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Watch ${movie.title} (${movie.year}) - ${movie.downloadUrl}")
            }
            startActivity(Intent.createChooser(shareIntent, "Share Movie"))
        }
    }

    private fun updatePlaylistButton() {
        val inPlaylist = PlaylistManager.isInPlaylist(this, movie.id)
        binding.btnAddToPlaylist.text = if (inPlaylist) "In Playlist ✓" else "+ Add to Playlist"
    }
}
