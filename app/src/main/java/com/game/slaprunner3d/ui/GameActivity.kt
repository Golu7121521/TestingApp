package com.game.slaprunner3d.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.game.slaprunner3d.R
import com.game.slaprunner3d.audio.AudioPrefs
import com.game.slaprunner3d.audio.GameAudioManager
import com.game.slaprunner3d.engine.GameGLSurfaceView
import com.game.slaprunner3d.engine.GameRenderer

class GameActivity : AppCompatActivity(), GameRenderer.GameEventListener {

    private lateinit var glSurfaceView: GameGLSurfaceView
    private lateinit var audioManager: GameAudioManager
    private lateinit var tvSlapCount: TextView
    private lateinit var tvDistance: TextView
    private lateinit var tvActionBanner: TextView
    private lateinit var pauseOverlay: LinearLayout

    private val uiHandler = Handler(Looper.getMainLooper())
    private var hideBannerRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        audioManager = GameAudioManager(this)

        glSurfaceView = findViewById(R.id.glSurfaceView)
        tvSlapCount = findViewById(R.id.tvSlapCount)
        tvDistance = findViewById(R.id.tvDistance)
        tvActionBanner = findViewById(R.id.tvActionBanner)
        pauseOverlay = findViewById(R.id.pauseOverlay)

        glSurfaceView.initRenderer(this)

        findViewById<Button>(R.id.btnLeft).setOnClickListener {
            glSurfaceView.moveLeft()
        }
        findViewById<Button>(R.id.btnRight).setOnClickListener {
            glSurfaceView.moveRight()
        }

        findViewById<Button>(R.id.btnPause).setOnClickListener {
            glSurfaceView.setPaused(true)
            pauseOverlay.visibility = View.VISIBLE
        }

        findViewById<Button>(R.id.btnResume).setOnClickListener {
            pauseOverlay.visibility = View.GONE
            glSurfaceView.setPaused(false)
        }

        findViewById<Button>(R.id.btnBackToMenu).setOnClickListener {
            finish()
        }
    }

    override fun onIntroPoopStarted() {
        audioManager.playIntroPoopSound()
        showBanner("💩 OOPS! RUN!", 1600L)
    }

    override fun onChaserShout() {
        audioManager.playChaserVoice()
        showBanner("😡 HEY! STOP RIGHT THERE!", 1800L)
    }

    override fun onSlapHit(totalSlaps: Int, distanceMeters: Int) {
        audioManager.playSlapVoice()
        AudioPrefs.saveBestScoreIfHigher(this, totalSlaps)
        runOnUiThread {
            tvSlapCount.text = "Slaps: $totalSlaps"
            tvDistance.text = "$distanceMeters m"
        }
        showBanner("💥 SLAP! #$totalSlaps", 650L)
    }

    override fun onHudUpdate(totalSlaps: Int, distanceMeters: Int) {
        runOnUiThread {
            tvSlapCount.text = "Slaps: $totalSlaps"
            tvDistance.text = "$distanceMeters m"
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
        glSurfaceView.setPaused(true)
        audioManager.stopChaser()
        audioManager.stopSlap()
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
        if (pauseOverlay.visibility != View.VISIBLE) {
            glSurfaceView.setPaused(false)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioManager.release()
    }
}
