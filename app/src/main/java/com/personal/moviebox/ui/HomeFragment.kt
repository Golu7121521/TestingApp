package com.personal.moviebox.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.personal.moviebox.adapter.MoviePosterAdapter
import com.personal.moviebox.api.StreamAddonEngine
import com.personal.moviebox.api.TmdbCatalogApi
import com.personal.moviebox.databinding.FragmentHomeBinding
import com.personal.moviebox.storage.AppSettings
import kotlinx.coroutines.launch

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: MoviePosterAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnTopSearch.setOnClickListener {
            (activity as? MainActivity)?.openSearchTab()
        }

        binding.btnManageAddons.setOnClickListener {
            showPluginsAndSettingsDialog()
        }

        adapter = MoviePosterAdapter(emptyList()) { movie ->
            val intent = Intent(requireContext(), MovieDetailActivity::class.java)
            intent.putExtra(MovieDetailActivity.EXTRA_MOVIE_ID, movie.id)
            startActivity(intent)
        }

        binding.rvHomeMovies.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvHomeMovies.adapter = adapter

        binding.chipTrending.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_ALL) }
        binding.chipNetflix.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_NETFLIX) }
        binding.chipPrime.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_PRIME) }
        binding.chipDisney.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_DISNEY) }
        binding.chipApple.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_APPLE) }

        loadCatalog(TmdbCatalogApi.PROVIDER_ALL)
    }

    private fun showPluginsAndSettingsDialog() {
        val ctx = requireContext()
        val currentAddons = StreamAddonEngine.getAddonUrls(ctx)

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }

        // 1. P2P Torrent Stream Toggle
        val switchP2p = SwitchCompat(ctx).apply {
            text = "Allow P2P Torrent Stream"
            isChecked = AppSettings.isP2pEnabled(ctx)
            setOnCheckedChangeListener { _, isChecked ->
                AppSettings.setP2pEnabled(ctx, isChecked)
                val status = if (isChecked) "P2P Torrent Streams Enabled" else "P2P Torrent Streams Disabled"
                Toast.makeText(ctx, status, Toast.LENGTH_SHORT).show()
            }
        }
        container.addView(switchP2p)

        // 2. Sync Repository Section
        val tvRepoLabel = TextView(ctx).apply {
            text = "Repository JSON URL (Sync all addons):"
            setPadding(0, 28, 0, 8)
        }
        container.addView(tvRepoLabel)

        val etRepoUrl = EditText(ctx).apply {
            hint = "https://example.com/repository.json"
            setText(AppSettings.getRepoUrl(ctx))
            isSingleLine = true
        }
        container.addView(etRepoUrl)

        val btnSyncRepo = Button(ctx).apply {
            text = "Sync Repository"
        }
        container.addView(btnSyncRepo)

        // 3. Single Addon URL Section
        val tvAddonLabel = TextView(ctx).apply {
            text = "Or add a single Stremio Addon URL (Installed: ${currentAddons.size}):"
            setPadding(0, 28, 0, 8)
        }
        container.addView(tvAddonLabel)

        val etAddonUrl = EditText(ctx).apply {
            hint = "https://addon-host/manifest.json"
            isSingleLine = true
        }
        container.addView(etAddonUrl)

        val dialog = AlertDialog.Builder(ctx)
            .setTitle("Plugins & Stream Settings")
            .setView(container)
            .setPositiveButton("Add Addon") { _, _ ->
                val url = etAddonUrl.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    StreamAddonEngine.addAddonUrl(ctx, url)
                    Toast.makeText(ctx, "Addon added", Toast.LENGTH_SHORT).show()
                } else if (url.isNotEmpty()) {
                    Toast.makeText(ctx, "Enter a valid http/https URL", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("Clear All") { _, _ ->
                StreamAddonEngine.clearAllAddons(ctx)
                Toast.makeText(ctx, "All addons cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .create()

        btnSyncRepo.setOnClickListener {
            val repoUrl = etRepoUrl.text.toString().trim()
            if (!repoUrl.startsWith("http://") && !repoUrl.startsWith("https://")) {
                Toast.makeText(ctx, "Enter a valid repository JSON URL", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AppSettings.setRepoUrl(ctx, repoUrl)
            btnSyncRepo.isEnabled = false
            btnSyncRepo.text = "Syncing..."
            viewLifecycleOwner.lifecycleScope.launch {
                val count = StreamAddonEngine.syncRepository(ctx, repoUrl)
                btnSyncRepo.isEnabled = true
                btnSyncRepo.text = "Sync Repository"
                if (count >= 0) {
                    Toast.makeText(ctx, "Synced! Installed $count new addon(s).", Toast.LENGTH_LONG).show()
                    dialog.dismiss()
                } else {
                    Toast.makeText(ctx, "Failed to sync repository. Check URL.", Toast.LENGTH_LONG).show()
                }
            }
        }

        dialog.show()
    }

    private fun loadCatalog(providerId: Int) {
        binding.progressHome.visibility = View.VISIBLE
        binding.tvHomeStatus.visibility = View.GONE

        viewLifecycleOwner.lifecycleScope.launch {
            val movies = TmdbCatalogApi.getCatalogMovies(providerId)
            if (_binding == null) return@launch
            binding.progressHome.visibility = View.GONE
            adapter.updateList(movies)
            if (movies.isEmpty()) {
                binding.tvHomeStatus.text = "Unable to load movies. Check your internet connection."
                binding.tvHomeStatus.visibility = View.VISIBLE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
