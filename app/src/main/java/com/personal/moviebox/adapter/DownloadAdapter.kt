package com.personal.moviebox.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.personal.moviebox.R
import com.personal.moviebox.databinding.ItemDownloadBinding
import com.personal.moviebox.model.Movie

class DownloadAdapter(
    private var movies: List<Movie>,
    private val onMovieClick: (Movie) -> Unit,
    private val onRemoveClick: (Movie) -> Unit
) : RecyclerView.Adapter<DownloadAdapter.DownloadViewHolder>() {

    inner class DownloadViewHolder(val binding: ItemDownloadBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DownloadViewHolder {
        val binding = ItemDownloadBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return DownloadViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DownloadViewHolder, position: Int) {
        val movie = movies[position]
        holder.binding.tvDownloadTitle.text = movie.title
        holder.binding.tvDownloadSubtitle.text = "${movie.year} • Saved in Downloads/MovieBox"

        Glide.with(holder.itemView.context)
            .load(movie.posterUrl)
            .placeholder(R.drawable.ic_placeholder)
            .centerCrop()
            .into(holder.binding.ivDownloadPoster)

        holder.itemView.setOnClickListener { onMovieClick(movie) }
        holder.binding.btnRemoveDownload.setOnClickListener { onRemoveClick(movie) }
    }

    override fun getItemCount(): Int = movies.size

    fun updateList(newList: List<Movie>) {
        movies = newList
        notifyDataSetChanged()
    }
}
