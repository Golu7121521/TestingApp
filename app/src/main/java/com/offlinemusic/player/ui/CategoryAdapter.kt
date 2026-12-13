package com.offlinemusic.player.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.offlinemusic.player.R
import com.offlinemusic.player.data.AlbumArtLoader
import com.offlinemusic.player.databinding.ItemCategoryBinding
import com.offlinemusic.player.model.CategoryItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CategoryAdapter(
    private val scope: CoroutineScope,
    private val onCategoryClick: (CategoryItem) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder>() {

    private var items: List<CategoryItem> = emptyList()

    fun submitList(newItems: List<CategoryItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(items[position], position)
    }

    override fun getItemCount(): Int = items.size

    inner class CategoryViewHolder(private val binding: ItemCategoryBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var artJob: Job? = null

        fun bind(item: CategoryItem, position: Int) {
            val ctx = binding.root.context
            binding.tvCategoryTitle.text = item.name
            val countText = if (item.songCount == 1) "1 track" else "${item.songCount} tracks"
            binding.tvCategorySubtitle.text = "${item.subtitle} • $countText"

            artJob?.cancel()
            val rep = item.representativeSong
            val cached = AlbumArtLoader.getCached(rep.id)
            if (cached != null) {
                binding.ivCategoryArt.setImageBitmap(cached)
            } else {
                binding.ivCategoryArt.setImageResource(R.drawable.ic_music_note_placeholder)
                artJob = scope.launch {
                    val bmp = AlbumArtLoader.loadArt(ctx, rep, 160)
                    if (bmp != null && bindingAdapterPosition == position) {
                        binding.ivCategoryArt.setImageBitmap(bmp)
                    }
                }
            }

            binding.root.setOnClickListener { onCategoryClick(item) }
        }
    }
}
