package com.templerunner.game

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class MainActivity : Activity() {

    private lateinit var glView: GLSurfaceView
    private lateinit var soundEngine: SoundEngine
    private lateinit var gameEngine: GameEngine

    private lateinit var hudOverlay: FrameLayout
    private lateinit var menuOverlay: LinearLayout
    private lateinit var pauseOverlay: LinearLayout
    private lateinit var gameOverOverlay: LinearLayout

    private lateinit var hudScoreText: TextView
    private lateinit var hudDistanceText: TextView
    private lateinit var hudCoinsText: TextView
    private lateinit var hudPowerUpText: TextView
    private lateinit var hudSoundBtn: Button

    private lateinit var menuStatsText: TextView
    private lateinit var menuSoundBtn: Button

    private lateinit var gameOverBadge: TextView
    private lateinit var gameOverStatsText: TextView

    private val uiHandler = Handler(Looper.getMainLooper())
    private var lastShownState: GameState? = null

    private var touchDownX = 0f
    private var touchDownY = 0f
    private var swipeHandled = false
    private var swipeThresholdPx = 72f

    private val prefs by lazy { getSharedPreferences("temple_runner_prefs", Context.MODE_PRIVATE) }

    private val hudUpdater = object : Runnable {
        override fun run() {
            val snap = gameEngine.getHudSnapshot()
            updateUi(snap)
            uiHandler.postDelayed(this, 60L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        swipeThresholdPx = 34f * resources.displayMetrics.density

        soundEngine = SoundEngine()
        gameEngine = GameEngine(soundEngine) { finalScore, runCoins ->
            val prevBest = prefs.getInt("high_score", 0)
            val prevCoins = prefs.getInt("total_coins", 0)
            val isNew = finalScore > prevBest
            prefs.edit()
                .putInt("high_score", maxOf(prevBest, finalScore))
                .putInt("total_coins", prevCoins + runCoins)
                .apply()
            isNew
        }

        val root = FrameLayout(this)

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(GameRenderer(gameEngine))
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, event -> handleTouch(event) }
        }
        root.addView(glView)

        buildHudOverlay(root)
        buildMenuOverlay(root)
        buildPauseOverlay(root)
        buildGameOverOverlay(root)

        setContentView(root)
        hideSystemUi()
        refreshMenuStats()
    }

    private fun handleTouch(event: MotionEvent): Boolean {
        if (gameEngine.state != GameState.PLAYING) return false

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x
                touchDownY = event.y
                swipeHandled = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (swipeHandled) return true
                val dx = event.x - touchDownX
                val dy = event.y - touchDownY
                if (abs(dx) > swipeThresholdPx || abs(dy) > swipeThresholdPx) {
                    swipeHandled = true
                    if (abs(dx) > abs(dy)) {
                        if (dx > 0f) gameEngine.onSwipeRight() else gameEngine.onSwipeLeft()
                    } else {
                        if (dy < 0f) gameEngine.onSwipeUp() else gameEngine.onSwipeDown()
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                swipeHandled = false
                return true
            }
        }
        return false
    }

    private fun buildHudOverlay(root: FrameLayout) {
        hudOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            setPadding(dp(16), dp(22), dp(16), dp(16))
        }

        // Top-left score & distance card
        val leftBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pillDrawable(Color.argb(165, 22, 16, 12), Color.rgb(218, 168, 52), 14)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        hudScoreText = TextView(this).apply {
            text = "SCORE 0"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        hudDistanceText = TextView(this).apply {
            text = "0 m  |  1.0x"
            setTextColor(Color.rgb(235, 205, 145))
            textSize = 13f
        }
        hudCoinsText = TextView(this).apply {
            text = "COINS: 0"
            setTextColor(Color.rgb(255, 212, 64))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }

        leftBox.addView(hudScoreText)
        leftBox.addView(hudDistanceText)
        leftBox.addView(hudCoinsText)

        hudOverlay.addView(
            leftBox,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            )
        )

        // Top-right Pause & Sound buttons
        val rightBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        hudSoundBtn = makeSmallButton("SFX ON") {
            toggleSound()
        }
        val pauseBtn = makeSmallButton("PAUSE") {
            gameEngine.pause()
        }

        rightBox.addView(hudSoundBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(8) })
        rightBox.addView(pauseBtn)

        hudOverlay.addView(
            rightBox,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            )
        )

        // Active power-up status pill at bottom-center
        hudPowerUpText = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = pillDrawable(Color.argb(195, 24, 92, 118), Color.rgb(90, 220, 255), 20)
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }
        hudOverlay.addView(
            hudPowerUpText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(24) }
        )

        root.addView(hudOverlay)
    }

    private fun buildMenuOverlay(root: FrameLayout) {
        menuOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(160, 14, 10, 8))
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }

        val title = TextView(this).apply {
            text = "TEMPLE RUNNER 3D"
            setTextColor(Color.rgb(252, 206, 72))
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "ENDLESS ANCIENT ESCAPE"
            setTextColor(Color.rgb(225, 198, 152))
            textSize = 13f
            letterSpacing = 0.16f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(22))
        }

        menuStatsText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            background = pillDrawable(Color.argb(180, 32, 24, 18), Color.rgb(180, 136, 48), 16)
            setPadding(dp(22), dp(14), dp(22), dp(14))
        }

        val playBtn = makePrimaryButton("PLAY NOW") {
            gameEngine.startNewRun()
        }

        menuSoundBtn = makeSecondaryButton("SOUND: ON") {
            toggleSound()
        }

        val controlsHint = TextView(this).apply {
            text = "Swipe Left / Right to Move\nSwipe Up to Jump  •  Swipe Down to Slide"
            setTextColor(Color.rgb(212, 196, 170))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(26), 0, 0)
        }

        menuOverlay.addView(title)
        menuOverlay.addView(subtitle)
        menuOverlay.addView(menuStatsText, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(24) })
        menuOverlay.addView(playBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        menuOverlay.addView(menuSoundBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        menuOverlay.addView(controlsHint)

        root.addView(menuOverlay)
    }

    private fun buildPauseOverlay(root: FrameLayout) {
        pauseOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(185, 12, 10, 8))
            setPadding(dp(32), dp(32), dp(32), dp(32))
            visibility = View.GONE
        }

        val heading = TextView(this).apply {
            text = "GAME PAUSED"
            setTextColor(Color.rgb(252, 206, 72))
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(24))
        }

        val resumeBtn = makePrimaryButton("RESUME") { gameEngine.resume() }
        val restartBtn = makeSecondaryButton("RESTART RUN") { gameEngine.startNewRun() }
        val menuBtn = makeSecondaryButton("MAIN MENU") {
            gameEngine.resetWorldForMenu()
            refreshMenuStats()
        }

        pauseOverlay.addView(heading)
        pauseOverlay.addView(resumeBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        pauseOverlay.addView(restartBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        pauseOverlay.addView(menuBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(pauseOverlay)
    }

    private fun buildGameOverOverlay(root: FrameLayout) {
        gameOverOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(195, 18, 8, 8))
            setPadding(dp(30), dp(30), dp(30), dp(30))
            visibility = View.GONE
        }

        val heading = TextView(this).apply {
            text = "RUN ENDED"
            setTextColor(Color.rgb(255, 102, 74))
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        gameOverBadge = TextView(this).apply {
            text = "NEW HIGH SCORE!"
            setTextColor(Color.rgb(255, 224, 96))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(12))
            visibility = View.GONE
        }

        gameOverStatsText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            background = pillDrawable(Color.argb(195, 34, 22, 18), Color.rgb(218, 152, 52), 16)
            setPadding(dp(22), dp(16), dp(22), dp(16))
        }

        val retryBtn = makePrimaryButton("PLAY AGAIN") { gameEngine.startNewRun() }
        val menuBtn = makeSecondaryButton("MAIN MENU") {
            gameEngine.resetWorldForMenu()
            refreshMenuStats()
        }

        gameOverOverlay.addView(heading)
        gameOverOverlay.addView(gameOverBadge)
        gameOverOverlay.addView(gameOverStatsText, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10); bottomMargin = dp(24) })
        gameOverOverlay.addView(retryBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) })
        gameOverOverlay.addView(menuBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        root.addView(gameOverOverlay)
    }

    private fun updateUi(snap: HudSnapshot) {
        if (snap.state != lastShownState) {
            lastShownState = snap.state
            menuOverlay.visibility = if (snap.state == GameState.MENU) View.VISIBLE else View.GONE
            hudOverlay.visibility = if (snap.state == GameState.PLAYING) View.VISIBLE else View.GONE
            pauseOverlay.visibility = if (snap.state == GameState.PAUSED) View.VISIBLE else View.GONE
            gameOverOverlay.visibility = if (snap.state == GameState.GAME_OVER) View.VISIBLE else View.GONE

            if (snap.state == GameState.MENU) {
                refreshMenuStats()
            } else if (snap.state == GameState.GAME_OVER) {
                val best = prefs.getInt("high_score", 0)
                gameOverBadge.visibility = if (snap.isNewBest) View.VISIBLE else View.GONE
                gameOverStatsText.text =
                    "Score: ${snap.score}\nDistance: ${snap.distanceMeters} m\nCoins Collected: ${snap.runCoins}\nBest Score: $best"
            }
        }

        if (snap.state == GameState.PLAYING) {
            hudScoreText.text = "SCORE ${snap.score}"
            hudDistanceText.text = String.format("%d m  |  %.1fx", snap.distanceMeters, snap.speedMultiplier)
            hudCoinsText.text = "COINS: ${snap.runCoins}"

            val parts = ArrayList<String>()
            if (snap.shieldTimeLeft > 0f) {
                parts.add(String.format("SHIELD %.1fs", snap.shieldTimeLeft))
            }
            if (snap.magnetTimeLeft > 0f) {
                parts.add(String.format("MAGNET %.1fs", snap.magnetTimeLeft))
            }
            if (parts.isNotEmpty()) {
                hudPowerUpText.text = parts.joinToString("   •   ")
                hudPowerUpText.visibility = View.VISIBLE
            } else {
                hudPowerUpText.visibility = View.GONE
            }
        }
    }

    private fun refreshMenuStats() {
        val best = prefs.getInt("high_score", 0)
        val totalCoins = prefs.getInt("total_coins", 0)
        menuStatsText.text = "BEST SCORE: $best\nTOTAL COINS: $totalCoins"
    }

    private fun toggleSound() {
        soundEngine.isMuted = !soundEngine.isMuted
        val on = !soundEngine.isMuted
        menuSoundBtn.text = if (on) "SOUND: ON" else "SOUND: OFF"
        hudSoundBtn.text = if (on) "SFX ON" else "MUTED"
    }

    private fun makePrimaryButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.rgb(28, 18, 8))
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.rgb(245, 192, 54), Color.rgb(255, 228, 130), 16)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            setOnClickListener { onClick() }
        }
    }

    private fun makeSecondaryButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.argb(190, 48, 38, 30), Color.rgb(190, 148, 72), 16)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { onClick() }
        }
    }

    private fun makeSmallButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            background = pillDrawable(Color.argb(175, 28, 22, 18), Color.rgb(218, 168, 52), 12)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            setOnClickListener { onClick() }
        }
    }

    private fun pillDrawable(fillColor: Int, strokeColor: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fillColor)
            setStroke(dp(2), strokeColor)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        uiHandler.post(hudUpdater)
    }

    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(hudUpdater)
        gameEngine.pause()
        glView.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        soundEngine.release()
    }
}
