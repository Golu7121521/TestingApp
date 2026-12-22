package com.personal.moviebox.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.personal.moviebox.adapter.DownloadAdapter
import com.personal.moviebox.databinding.FragmentDownloadBinding
import com.personal.moviebox.storage.DownloadTracker

class DownloadFragment : Fragment() {

    private var _binding: FragmentDownloadBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: DownloadAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDownloadBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = DownloadAdapter(
            movies = emptyList(),
            onMovieClick = { movie ->
                val intent = Intent(requireContext(), MovieDetailActivity::class.java)
                intent.putExtra(MovieDetailActivity.EXTRA_MOVIE_ID, movie.id)
                startActivity(intent)
            },
            onRemoveClick = { movie ->
                DownloadTracker.removeDownloadedMovie(requireContext(), movie.id)
                Toast.makeText(requireContext(), "Removed from downloads", Toast.LENGTH_SHORT).show()
                refreshDownloads()
            }
        )

        binding.rvDownloads.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDownloads.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        refreshDownloads()
    }

    private fun refreshDownloads() {
        val list = DownloadTracker.getDownloadedMovies(requireContext())
        adapter.updateList(list)
        binding.tvEmptyDownloads.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
