package com.personal.moviebox.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.personal.moviebox.adapter.MoviePosterAdapter
import com.personal.moviebox.databinding.FragmentPlaylistBinding
import com.personal.moviebox.storage.PlaylistManager

class PlaylistFragment : Fragment() {

    private var _binding: FragmentPlaylistBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: MoviePosterAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPlaylistBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = MoviePosterAdapter(emptyList()) { movie ->
            val intent = Intent(requireContext(), MovieDetailActivity::class.java)
            intent.putExtra(MovieDetailActivity.EXTRA_MOVIE_ID, movie.id)
            startActivity(intent)
        }

        binding.rvPlaylist.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvPlaylist.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        val list = PlaylistManager.getPlaylistMovies(requireContext())
        adapter.updateList(list)
        binding.tvEmptyPlaylist.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
