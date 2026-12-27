package com.game.slaprunner3d.ui

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.game.slaprunner3d.R
import com.game.slaprunner3d.audio.AudioPrefs
import com.game.slaprunner3d.audio.GameAudioManager
import com.game.slaprunner3d.engine.GameGLSurfaceView
import com.game.slaprunner3d.engine.GameRenderer

class MainActivity : AppCompatActivity(), GameRenderer.GameEventListener {

    private enum class ScreenState { MENU, SETTINGS, PLAYING, PAUSED, GAME_OVER }

    private var screenState = ScreenState.MENU

    private lateinit var glSurfaceView: GameGLSurfaceView
    private lateinit var audioManager: GameAudioManager

    // Overlays
    private lateinit var menuOverlay: LinearLayout
    private lateinit var settingsOverlay: ScrollView
    private lateinit var hudOverlay: FrameLayout
    private lateinit var pauseOverlay: LinearLayout
    private lateinit var gameOverOverlay: LinearLayout

    // Menu views
    private lateinit var tvMenuBestScore: TextView
    private lateinit var btnQuickSound: Button

    // Settings views
    private lateinit var switchMasterSound: SwitchCompat
    private lateinit var tvMusicVolLabel: TextView
    private lateinit var seekMusicVolume: SeekBar
    private lateinit var tvSfxVolLabel: TextView
    private lateinit var seekSfxVolume: SeekBar
    private lateinit var tvChaserStatus: TextView
    private lateinit var slapSlotsContainer: LinearLayout
    private val slotStatusViews = mutableListOf<TextView>()

    // HUD & Game Over views
    private lateinit var tvScore: TextView
    private lateinit var tvSlaps: TextView
    private lateinit var tvDistanceBest: TextView
    private lateinit var tvActionBanner: TextView
    private lateinit var tvGameOverSummary: TextView

    private val uiHandler = Handler(Looper.getMainLooper())
    private var hideBannerRunnable: Runnable? = null

    private var pickingForChaser = true
    private var pickingSlapSlotIndex = 0

    // Android Storage Access Framework (SAF) MP3 picker — no storage permissions required
    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val result = AudioPrefs.importMp3FromUri(
            context = this,
            uri = uri,
            isChaser = pickingForChaser,
            slotIndex = pickingSlapSlotIndex
        )
        Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
        refreshSettingsUI()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        audioManager = GameAudioManager(this)
        bindViews()
        setupMenuListeners()
        setupSettingsListeners()
        setupGameplayListeners()
        setupBackButtonHandler()

        glSurfaceView.initRenderer(this)
        buildSlapVoiceSlots()
        refreshMenuUI()
        refreshSettingsUI()
        switchScreen(ScreenState.MENU)
        audioManager.startBackgroundMusic()
    }

    private fun bindViews() {
        glSurfaceView = findViewById(R.id.glSurfaceView)
        menuOverlay = findViewById(R.id.menuOverlay)
        settingsOverlay = findViewById(R.id.settingsOverlay)
        hudOverlay = findViewById(R.id.hudOverlay)
        pauseOverlay = findViewById(R.id.pauseOverlay)
        gameOverOverlay = findViewById(R.id.gameOverOverlay)

        tvMenuBestScore = findViewById(R.id.tvMenuBestScore)
        btnQuickSound = findViewById(R.id.btnQuickSound)

        switchMasterSound = findViewById(R.id.switchMasterSound)
        tvMusicVolLabel = findViewById(R.id.tvMusicVolLabel)
        seekMusicVolume = findViewById(R.id.seekMusicVolume)
        tvSfxVolLabel = findViewById(R.id.tvSfxVolLabel)
        seekSfxVolume = findViewById(R.id.seekSfxVolume)
        tvChaserStatus = findViewById(R.id.tvChaserAudioStatus)
        slapSlotsContainer = findViewById(R.id.slapSlotsContainer)

        tvScore = findViewById(R.id.tvScore)
        tvSlaps = findViewById(R.id.tvSlaps)
        tvDistanceBest = findViewById(R.id.tvDistanceBest)
        tvActionBanner = findViewById(R.id.tvActionBanner)
        tvGameOverSummary = findViewById(R.id.tvGameOverSummary)
    }

    private fun setupMenuListeners() {
        findViewById<Button>(R.id.btnPlay).setOnClickListener {
            audioManager.playMenuClick()
            startNewGame()
        }

        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            audioManager.playMenuClick()
            refreshSettingsUI()
            switchScreen(ScreenState.SETTINGS)
        }

        btnQuickSound.setOnClickListener {
            val next = !AudioPrefs.isMasterSoundEnabled(this)
            AudioPrefs.setMasterSoundEnabled(this, next)
            audioManager.applyVolumeSettings()
            if (next) audioManager.playMenuClick()
            refreshMenuUI()
            refreshSettingsUI()
        }
    }

    private fun setupSettingsListeners() {
        findViewById<Button>(R.id.btnSettingsBack).setOnClickListener {
            audioManager.playMenuClick()
            audioManager.stopActiveDialogue()
            refreshMenuUI()
            switchScreen(ScreenState.MENU)
        }

        switchMasterSound.setOnCheckedChangeListener { _, isChecked ->
            AudioPrefs.setMasterSoundEnabled(this, isChecked)
            audioManager.applyVolumeSettings()
            refreshMenuUI()
        }

        seekMusicVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                tvMusicVolLabel.text = "Background Music Volume: $progress%"
                if (fromUser) {
                    AudioPrefs.setMusicVolumePct(this@MainActivity, progress)
                    audioManager.applyVolumeSettings()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        seekSfxVolume.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                tvSfxVolLabel.text = "Sound Effects Volume: $progress%"
                if (fromUser) {
                    AudioPrefs.setSfxVolumePct(this@MainActivity, progress)
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        findViewById<Button>(R.id.btnPickChaserAudio).setOnClickListener {
            audioManager.playMenuClick()
            pickingForChaser = true
            audioPickerLauncher.launch(arrayOf("audio/mpeg"))
        }

        findViewById<Button>(R.id.btnPlayChaserAudio).setOnClickListener {
            audioManager.playChaserDialogue()
        }

        findViewById<Button>(R.id.btnClearChaserAudio).setOnClickListener {
            AudioPrefs.clearChaserAudio(this)
            audioManager.stopActiveDialogue()
            refreshSettingsUI()
            Toast.makeText(this, "Chaser dialogue reset to default", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnResetAllAudio).setOnClickListener {
            AudioPrefs.resetAllCustomAudio(this)
            audioManager.stopActiveDialogue()
            refreshSettingsUI()
            Toast.makeText(this, "All custom dialogues reset to default", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupGameplayListeners() {
        findViewById<Button>(R.id.btnLeft).setOnClickListener { glSurfaceView.moveLeft() }
        findViewById<Button>(R.id.btnRight).setOnClickListener { glSurfaceView.moveRight() }
        findViewById<Button>(R.id.btnSlap).setOnClickListener { glSurfaceView.triggerSlap() }

        findViewById<Button>(R.id.btnPause).setOnClickListener {
            audioManager.playMenuClick()
            glSurfaceView.setPaused(true)
            audioManager.stopActiveDialogue()
            switchScreen(ScreenState.PAUSED)
        }

        findViewById<Button>(R.id.btnResume).setOnClickListener {
            audioManager.playMenuClick()
            glSurfaceView.setPaused(false)
            switchScreen(ScreenState.PLAYING)
        }

        findViewById<Button>(R.id.btnPauseRestart).setOnClickListener {
            audioManager.playMenuClick()
            startNewGame()
        }

        findViewById<Button>(R.id.btnPauseMenu).setOnClickListener {
            audioManager.playMenuClick()
            returnToMenu()
        }

        findViewById<Button>(R.id.btnGameOverRestart).setOnClickListener {
            audioManager.playMenuClick()
            startNewGame()
        }

        findViewById<Button>(R.id.btnGameOverMenu).setOnClickListener {
            audioManager.playMenuClick()
            returnToMenu()
        }
    }

    private fun setupBackButtonHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (screenState) {
                    ScreenState.SETTINGS -> {
                        audioManager.stopActiveDialogue()
                        refreshMenuUI()
                        switchScreen(ScreenState.MENU)
                    }
                    ScreenState.PLAYING -> {
                        glSurfaceView.setPaused(true)
                        audioManager.stopActiveDialogue()
                        switchScreen(ScreenState.PAUSED)
                    }
                    ScreenState.PAUSED -> {
                        glSurfaceView.setPaused(false)
                        switchScreen(ScreenState.PLAYING)
                    }
                    ScreenState.GAME_OVER -> returnToMenu()
                    ScreenState.MENU -> finish()
                }
            }
        })
    }

    private fun buildSlapVoiceSlots() {
        slapSlotsContainer.removeAllViews()
        slotStatusViews.clear()
        val inflater = LayoutInflater.from(this)

        for (index in 0 until AudioPrefs.SLAP_SLOT_COUNT) {
            val row = inflater.inflate(R.layout.item_slap_audio_slot, slapSlotsContainer, false)
            val tvTitle = row.findViewById<TextView>(R.id.tvSlotTitle)
            val tvStatus = row.findViewById<TextView>(R.id.tvSlotStatus)
            val btnPick = row.findViewById<Button>(R.id.btnPickSlot)
            val btnPlay = row.findViewById<Button>(R.id.btnPlaySlot)
            val btnClear = row.findViewById<Button>(R.id.btnClearSlot)

            tvTitle.text = "Slap Voice ${index + 1}"
            slotStatusViews.add(tvStatus)

            btnPick.setOnClickListener {
                audioManager.playMenuClick()
                pickingForChaser = false
                pickingSlapSlotIndex = index
                audioPickerLauncher.launch(arrayOf("audio/mpeg"))
            }

            btnPlay.setOnClickListener {
                audioManager.playSlapInteraction(specificSlotIndex = index)
            }

            btnClear.setOnClickListener {
                AudioPrefs.clearSlapAudio(this, index)
                audioManager.stopActiveDialogue()
                refreshSettingsUI()
                Toast.makeText(this, "Slap Voice ${index + 1} reset", Toast.LENGTH_SHORT).show()
            }

            slapSlotsContainer.addView(row)
        }
    }

    private fun refreshMenuUI() {
        tvMenuBestScore.text = "BEST: ${AudioPrefs.getBestScore(this)}"
        val on = AudioPrefs.isMasterSoundEnabled(this)
        btnQuickSound.text = getString(if (on) R.string.sound_on else R.string.sound_off)
    }

    private fun refreshSettingsUI() {
        switchMasterSound.isChecked = AudioPrefs.isMasterSoundEnabled(this)
        val musicPct = AudioPrefs.getMusicVolumePct(this)
        val sfxPct = AudioPrefs.getSfxVolumePct(this)
        seekMusicVolume.progress = musicPct
        seekSfxVolume.progress = sfxPct
        tvMusicVolLabel.text = "Background Music Volume: $musicPct%"
        tvSfxVolLabel.text = "Sound Effects Volume: $sfxPct%"

        tvChaserStatus.text = AudioPrefs.getChaserDisplayInfo(this) ?: getString(R.string.no_audio_set)
        for (i in 0 until AudioPrefs.SLAP_SLOT_COUNT) {
            slotStatusViews[i].text = AudioPrefs.getSlapDisplayInfo(this, i) ?: getString(R.string.no_audio_set)
        }
    }

    private fun startNewGame() {
        tvScore.text = "Score: 0"
        tvSlaps.text = "Slaps: 0"
        tvDistanceBest.text = "0 m  •  Best: ${AudioPrefs.getBestScore(this)}"
        switchScreen(ScreenState.PLAYING)
        glSurfaceView.startNewRun()
    }

    private fun returnToMenu() {
        audioManager.stopActiveDialogue()
        refreshMenuUI()
        switchScreen(ScreenState.MENU)
        glSurfaceView.startMenuMode()
    }

    private fun switchScreen(target: ScreenState) {
        screenState = target
        setOverlayVisible(menuOverlay, target == ScreenState.MENU)
        setOverlayVisible(settingsOverlay, target == ScreenState.SETTINGS)
        setOverlayVisible(hudOverlay, target == ScreenState.PLAYING)
        setOverlayVisible(pauseOverlay, target == ScreenState.PAUSED)
        setOverlayVisible(gameOverOverlay, target == ScreenState.GAME_OVER)
    }

    private fun setOverlayVisible(view: View, visible: Boolean) {
        if (visible) {
            view.alpha = 0f
            view.visibility = View.VISIBLE
            view.animate().alpha(1f).setDuration(180L).start()
        } else {
            view.visibility = View.GONE
        }
    }

    // --- GameRenderer.GameEventListener Callbacks ---
    override fun onIntroStarted() {
        audioManager.playIntroComedySound()
        showBanner("OOPS! TIME TO RUN!", 1500L)
    }

    override fun onChaserShout() {
        audioManager.playChaserDialogue()
        showBanner("HEY! STOP RIGHT THERE!", 1800L)
    }

    override fun onFootstep() {
        audioManager.playFootstep()
    }

    override fun onSlapHit(score: Int, totalSlaps: Int, distanceMeters: Int) {
        audioManager.playSlapInteraction()
        AudioPrefs.saveBestScoreIfHigher(this, score)
        updateHudText(score, totalSlaps, distanceMeters)
        showBanner("SLAP! +25", 650L)
    }

    override fun onObstacleStumble() {
        audioManager.playObstacleBump()
        showBanner("WATCH OUT! HE'S RIGHT BEHIND YOU!", 1600L)
    }

    override fun onHudUpdate(score: Int, totalSlaps: Int, distanceMeters: Int) {
        updateHudText(score, totalSlaps, distanceMeters)
    }

    override fun onGameOver(finalScore: Int, totalSlaps: Int, distanceMeters: Int) {
        audioManager.stopActiveDialogue()
        audioManager.playGameOverSound()
        val isNewBest = AudioPrefs.saveBestScoreIfHigher(this, finalScore)
        val best = AudioPrefs.getBestScore(this)

        runOnUiThread {
            val badge = if (isNewBest) "\nNEW BEST SCORE!" else ""
            tvGameOverSummary.text =
                "Score: $finalScore\nSlaps: $totalSlaps\nDistance: $distanceMeters m\nBest Score: $best$badge"
            switchScreen(ScreenState.GAME_OVER)
        }
    }

    private fun updateHudText(score: Int, totalSlaps: Int, distanceMeters: Int) {
        val best = maxOf(AudioPrefs.getBestScore(this), score)
        runOnUiThread {
            tvScore.text = "Score: $score"
            tvSlaps.text = "Slaps: $totalSlaps"
            tvDistanceBest.text = "$distanceMeters m  •  Best: $best"
        }
    }

    private fun showBanner(text: String, durationMs: Long) {
        uiHandler.post {
            hideBannerRunnable?.let { uiHandler.removeCallbacks(it) }
            tvActionBanner.text = text
            tvActionBanner.visibility = View.VISIBLE
            val task = Runnable { tvActionBanner.visibility = View.GONE }
            hideBannerRunnable = task
            uiHandler.postDelayed(task, durationMs)
        }
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
        audioManager.pauseBackgroundMusic()
        audioManager.stopActiveDialogue()
        if (screenState == ScreenState.PLAYING) {
            glSurfaceView.setPaused(true)
            switchScreen(ScreenState.PAUSED)
        }
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
        audioManager.resumeBackgroundMusic()
    }

    override fun onDestroy() {
        super.onDestroy()
        audioManager.release()
    }
}
