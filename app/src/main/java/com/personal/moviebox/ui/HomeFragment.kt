package com.personal.moviebox.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.personal.moviebox.adapter.MoviePosterAdapter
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

        adapter = MoviePosterAdapter(emptyList()) { movie ->
            val intent = Intent(requireContext(), MovieDetailActivity::class.java)
            intent.putExtra(MovieDetailActivity.EXTRA_MOVIE_ID, movie.id)
            startActivity(intent)
        }

        binding.rvHomeMovies.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvHomeMovies.adapter = adapter

        // Streaming Catalogs Chips (Netflix, Prime, Disney+, Apple TV+)
        binding.chipTrending.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_ALL) }
        binding.chipNetflix.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_NETFLIX) }
        binding.chipPrime.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_PRIME) }
        binding.chipDisney.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_DISNEY) }
        binding.chipApple.setOnClickListener { loadCatalog(TmdbCatalogApi.PROVIDER_APPLE) }

        loadCatalog(TmdbCatalogApi.PROVIDER_ALL)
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
