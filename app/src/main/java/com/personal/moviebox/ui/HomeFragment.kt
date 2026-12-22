package com.personal.moviebox.ui

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.personal.moviebox.adapter.MoviePosterAdapter
import com.personal.moviebox.api.StreamAddonEngine
import com.personal.moviebox.api.TmdbCatalogApi
import com.personal.moviebox.databinding.FragmentHomeBinding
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
            showAddonsDialog()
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

    private fun showAddonsDialog() {
        val currentAddons = StreamAddonEngine.getAddonUrls(requireContext())
        val input = EditText(requireContext()).apply {
            hint = "https://addon-host/manifest.json"
            setPadding(40, 24, 40, 24)
        }

        val message = if (currentAddons.isEmpty()) {
            "Paste any Stremio-compatible stream addon manifest.json URL to enable live movie streams."
        } else {
            "Installed Addons (${currentAddons.size}):\n" + currentAddons.joinToString("\n")
        }

        AlertDialog.Builder(requireContext())
            .setTitle("Stream Addons")
            .setMessage(message)
            .setView(input)
            .setPositiveButton("Add Addon") { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    StreamAddonEngine.addAddonUrl(requireContext(), url)
                    Toast.makeText(requireContext(), "Addon added", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "Enter a valid http/https URL", Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton("Clear All") { _, _ ->
                currentAddons.forEach { StreamAddonEngine.removeAddonUrl(requireContext(), it) }
                Toast.makeText(requireContext(), "All addons cleared", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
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
