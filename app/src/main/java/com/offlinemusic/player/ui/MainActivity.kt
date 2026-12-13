package com.offlinemusic.player.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.tabs.TabLayout
import com.offlinemusic.player.R
import com.offlinemusic.player.data.AlbumArtLoader
import com.offlinemusic.player.data.FavoritesManager
import com.offlinemusic.player.data.MusicRepository
import com.offlinemusic.player.databinding.ActivityMainBinding
import com.offlinemusic.player.model.CategoryItem
import com.offlinemusic.player.model.Song
import com.offlinemusic.player.model.SortOrder
import com.offlinemusic.player.service.MusicService
import com.offlinemusic.player.service.PlaybackUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var favoritesManager: FavoritesManager
    private lateinit var songAdapter: SongAdapter
    private lateinit var categoryAdapter: CategoryAdapter

    private var musicService: MusicService? = null
    private var isBound = false
    private var stateCollectJob: Job? = null

    private var allSongs: List<Song> = emptyList()
    private var displayedSongs: List<Song> = emptyList()
    private var activeCategory: CategoryItem? = null
    private var selectedTab: Int = 0
    private var currentSort: SortOrder = SortOrder.TITLE
    private var searchQuery: String = ""

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = hasAudioPermission()
        if (audioGranted) {
            binding.permissionLayout.visibility = View.GONE
            loadLibrary()
        } else {
            binding.permissionLayout.visibility = View.VISIBLE
            Toast.makeText(this, getString(R.string.permission_required_toast), Toast.LENGTH_SHORT).show()
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            isBound = true
            observePlayback()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            musicService = null
            stateCollectJob?.cancel()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyInsets()
        favoritesManager = FavoritesManager(this)
        setupRecyclerView()
        setupTabs()
        setupSearchAndControls()
        setupMiniPlayer()
        startAndBindMusicService()

        if (hasAudioPermission()) {
            binding.permissionLayout.visibility = View.GONE
            loadLibrary()
        } else {
            binding.permissionLayout.visibility = View.VISIBLE
            requestPermissionsIfNeeded()
        }
    }

    private fun applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun setupRecyclerView() {
        songAdapter = SongAdapter(
            scope = lifecycleScope,
            onSongClick = { _, position ->
                musicService?.playQueue(displayedSongs, position)
            },
            onMoreClick = { song -> showSongOptionsDialog(song) }
        )

        categoryAdapter = CategoryAdapter(
            scope = lifecycleScope,
            onCategoryClick = { category ->
                activeCategory = category
                renderCurrentView()
            }
        )

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = songAdapter
    }

    private fun setupTabs() {
        val tabs = listOf("Songs", "Albums", "Artists", "Folders", "Favorites")
        tabs.forEach { title ->
            binding.tabLayout.addTab(binding.tabLayout.newTab().setText(title))
        }
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                selectedTab = tab?.position ?: 0
                activeCategory = null
                renderCurrentView()
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {
                activeCategory = null
                renderCurrentView()
            }
        })
    }

    private fun setupSearchAndControls() {
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim().orEmpty()
                binding.btnClearSearch.visibility = if (searchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                renderCurrentView()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
        }

        binding.btnSort.setOnClickListener {
            showSortDialog()
        }

        binding.btnShuffleAll.setOnClickListener {
            if (displayedSongs.isNotEmpty()) {
                val randomIdx = displayedSongs.indices.random()
                musicService?.playQueue(displayedSongs, randomIdx)
            } else if (allSongs.isNotEmpty()) {
                val randomIdx = allSongs.indices.random()
                musicService?.playQueue(allSongs, randomIdx)
            }
        }

        binding.btnCategoryBack.setOnClickListener {
            activeCategory = null
            renderCurrentView()
        }

        binding.btnGrantPermission.setOnClickListener {
            requestPermissionsIfNeeded()
        }
    }

    private fun setupMiniPlayer() {
        binding.miniPlayerCard.setOnClickListener {
            startActivity(Intent(this, NowPlayingActivity::class.java))
        }
        binding.btnMiniPlayPause.setOnClickListener {
            musicService?.togglePlayPause()
        }
        binding.btnMiniNext.setOnClickListener {
            musicService?.playNext(fromUser = true)
        }
    }

    private fun startAndBindMusicService() {
        val intent = Intent(this, MusicService::class.java)
        startService(intent)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun observePlayback() {
        stateCollectJob?.cancel()
        stateCollectJob = lifecycleScope.launch {
            musicService?.uiState?.collectLatest { state ->
                updateMiniPlayer(state)
            }
        }
    }

    private fun updateMiniPlayer(state: PlaybackUiState) {
        val song = state.currentSong
        if (song == null) {
            binding.miniPlayerCard.visibility = View.GONE
            songAdapter.setPlayingSongId(-1L)
            return
        }

        binding.miniPlayerCard.visibility = View.VISIBLE
        songAdapter.setPlayingSongId(song.id)
        binding.tvMiniTitle.text = song.title
        binding.tvMiniArtist.text = song.artist
        binding.btnMiniPlayPause.setImageResource(
            if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )

        val progress = if (state.durationMs > 0) {
            ((state.positionMs * 1000) / state.durationMs).toInt().coerceIn(0, 1000)
        } else 0
        binding.miniProgressBar.max = 1000
        binding.miniProgressBar.progress = progress

        val cached = AlbumArtLoader.getCached(song.id)
        if (cached != null) {
            binding.ivMiniArt.setImageBitmap(cached)
        } else {
            binding.ivMiniArt.setImageResource(R.drawable.ic_music_note_placeholder)
            lifecycleScope.launch {
                val bmp = AlbumArtLoader.loadArt(this@MainActivity, song, 140)
                if (bmp != null && musicService?.uiState?.value?.currentSong?.id == song.id) {
                    binding.ivMiniArt.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun loadLibrary() {
        binding.progressLoading.visibility = View.VISIBLE
        lifecycleScope.launch {
            allSongs = MusicRepository.loadAllSongs(this@MainActivity)
            binding.progressLoading.visibility = View.GONE
            renderCurrentView()
        }
    }

    private fun renderCurrentView() {
        val sortedAll = MusicRepository.sortSongs(allSongs, currentSort)
        val filteredAll = if (searchQuery.isBlank()) {
            sortedAll
        } else {
            val q = searchQuery.lowercase()
            sortedAll.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.folder.lowercase().contains(q)
            }
        }

        val currentCat = activeCategory
        if (currentCat != null) {
            binding.categoryHeaderBar.visibility = View.VISIBLE
            binding.tvCategoryHeaderTitle.text = currentCat.name
            val catSongs = MusicRepository.sortSongs(currentCat.songs, currentSort).filter {
                searchQuery.isBlank() ||
                    it.title.lowercase().contains(searchQuery.lowercase()) ||
                    it.artist.lowercase().contains(searchQuery.lowercase())
            }
            displayedSongs = catSongs
            binding.recyclerView.adapter = songAdapter
            songAdapter.submitList(displayedSongs)
            updateSummaryAndEmpty(displayedSongs.size, "No matching songs found")
            return
        }

        binding.categoryHeaderBar.visibility = View.GONE

        when (selectedTab) {
            0 -> {
                displayedSongs = filteredAll
                binding.recyclerView.adapter = songAdapter
                songAdapter.submitList(displayedSongs)
                updateSummaryAndEmpty(displayedSongs.size, "No audio files found on this device")
            }
            1 -> {
                val albums = filteredAll.groupBy { it.album }.map { (albumName, tracks) ->
                    CategoryItem(
                        name = albumName,
                        subtitle = tracks.first().artist,
                        songCount = tracks.size,
                        representativeSong = tracks.first(),
                        songs = tracks
                    )
                }.sortedBy { it.name.lowercase() }
                binding.recyclerView.adapter = categoryAdapter
                categoryAdapter.submitList(albums)
                updateSummaryAndEmpty(albums.size, "No albums found", unit = "albums")
            }
            2 -> {
                val artists = filteredAll.groupBy { it.artist }.map { (artistName, tracks) ->
                    val albumCount = tracks.map { it.album }.distinct().size
                    CategoryItem(
                        name = artistName,
                        subtitle = if (albumCount == 1) "1 album" else "$albumCount albums",
                        songCount = tracks.size,
                        representativeSong = tracks.first(),
                        songs = tracks
                    )
                }.sortedBy { it.name.lowercase() }
                binding.recyclerView.adapter = categoryAdapter
                categoryAdapter.submitList(artists)
                updateSummaryAndEmpty(artists.size, "No artists found", unit = "artists")
            }
            3 -> {
                val folders = filteredAll.groupBy { it.folder }.map { (folderName, tracks) ->
                    CategoryItem(
                        name = folderName,
                        subtitle = "Folder",
                        songCount = tracks.size,
                        representativeSong = tracks.first(),
                        songs = tracks
                    )
                }.sortedBy { it.name.lowercase() }
                binding.recyclerView.adapter = categoryAdapter
                categoryAdapter.submitList(folders)
                updateSummaryAndEmpty(folders.size, "No music folders found", unit = "folders")
            }
            4 -> {
                val favIds = favoritesManager.getFavoriteIds()
                displayedSongs = filteredAll.filter { favIds.contains(it.id) }
                binding.recyclerView.adapter = songAdapter
                songAdapter.submitList(displayedSongs)
                updateSummaryAndEmpty(displayedSongs.size, "No favorite songs yet.\nTap the heart icon to save tracks.")
            }
        }
    }

    private fun updateSummaryAndEmpty(count: Int, emptyMsg: String, unit: String = "tracks") {
        binding.tvLibraryCount.text = "$count $unit"
        if (count == 0 && binding.permissionLayout.visibility != View.VISIBLE) {
            binding.tvEmptyState.text = emptyMsg
            binding.tvEmptyState.visibility = View.VISIBLE
        } else {
            binding.tvEmptyState.visibility = View.GONE
        }
    }

    private fun showSortDialog() {
        val orders = SortOrder.entries.toTypedArray()
        val labels = orders.map { it.label }.toTypedArray()
        val checked = orders.indexOf(currentSort)
        AlertDialog.Builder(this)
            .setTitle("Sort Songs By")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                currentSort = orders[which]
                renderCurrentView()
                dialog.dismiss()
            }
            .show()
    }

    private fun showSongOptionsDialog(song: Song) {
        val isFav = favoritesManager.isFavorite(song.id)
        val favOption = if (isFav) "Remove from Favorites" else "Add to Favorites"
        val options = arrayOf(favOption, "Track Details")

        AlertDialog.Builder(this)
            .setTitle(song.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val added = favoritesManager.toggleFavorite(song.id)
                        Toast.makeText(
                            this,
                            if (added) "Added to Favorites" else "Removed from Favorites",
                            Toast.LENGTH_SHORT
                        ).show()
                        if (selectedTab == 4) renderCurrentView()
                    }
                    1 -> showTrackDetails(song)
                }
            }
            .show()
    }

    private fun showTrackDetails(song: Song) {
        val info = buildString {
            appendLine("Title: ${song.title}")
            appendLine("Artist: ${song.artist}")
            appendLine("Album: ${song.album}")
            appendLine("Duration: ${MusicRepository.formatDuration(song.duration)}")
            appendLine("Size: ${MusicRepository.formatFileSize(song.size)}")
            appendLine("Folder: ${song.folder}")
            if (song.path.isNotBlank()) {
                append("Path: ${song.path}")
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Track Details")
            .setMessage(info)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun hasAudioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermissionsIfNeeded() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    override fun onResume() {
        super.onResume()
        if (hasAudioPermission() && allSongs.isEmpty()) {
            loadLibrary()
        } else if (selectedTab == 4) {
            renderCurrentView()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stateCollectJob?.cancel()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }
}
