package com.slaprunner.game

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity(), GameEventListener {

    private lateinit var glView: GLSurfaceView
    private lateinit var renderer: GameRenderer
    private lateinit var sound: SoundEngine

    // Touch drag tracking
    private var lastTouchX = 0f
    private var startTouchY = 0f

    // Overlays
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var loadingBar: ProgressBar
    private lateinit var loadingText: TextView

    private lateinit var menuOverlay: LinearLayout
    private lateinit var menuBestText: TextView
    private lateinit var soundToggleBtn: Button

    private lateinit var hudOverlay: FrameLayout
    private lateinit var levelText: TextView
    private lateinit var levelProgressBar: ProgressBar
    private lateinit var coinsText: TextView
    private lateinit var powerFillView: View
    private lateinit var slapBadgeText: TextView
    private lateinit var plusFloatText: TextView
    private lateinit var angryEmojiText: TextView
    private lateinit var beatdownBanner: TextView

    private lateinit var gameOverOverlay: LinearLayout
    private lateinit var goScoreText: TextView
    private lateinit var goSlapsText: TextView
    private lateinit var goBestText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var bestScore = 0
    private val powerBarMaxHeightPx = 360

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("slap_runner_prefs", Context.MODE_PRIVATE)
        bestScore = prefs.getInt("best_score", 0)

        sound = SoundEngine()
        renderer = GameRenderer(sound, this)

        val root = FrameLayout(this)

        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        root.addView(glView)

        // Smooth drag left/right + swipe up to jump
        glView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    startTouchY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastTouchX
                    lastTouchX = event.x
                    if (v.width > 0) {
                        renderer.dragHorizontal(dx / v.width.toFloat())
                    }
                    val dy = event.y - startTouchY
                    if (dy < -110f) {
                        renderer.jump()
                        startTouchY = event.y
                    }
                }
            }
            true
        }

        buildHudOverlay(root)
        buildMenuOverlay(root)
        buildGameOverOverlay(root)
        buildLoadingOverlay(root)

        setContentView(root)
        startLoadingSequence()
    }

    private fun buildLoadingOverlay(root: FrameLayout) {
        loadingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#1AA8C2"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "SLAP RUNNER 3D"
            textSize = 34f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(6f, 2f, 2f, Color.parseColor("#33000000"))
        }

        val subtitle = TextView(this).apply {
            text = "Slap everyone on the pier. Outrun the crowd!"
            textSize = 15f
            setTextColor(Color.parseColor("#E8FBFF"))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 48)
        }

        loadingBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        loadingText = TextView(this).apply {
            text = "Loading... 0%"
            textSize = 14f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }

        loadingOverlay.addView(title)
        loadingOverlay.addView(subtitle)
        loadingOverlay.addView(loadingBar)
        loadingOverlay.addView(loadingText)
        root.addView(loadingOverlay)
    }

    private fun startLoadingSequence() {
        var progress = 0
        val runnable = object : Runnable {
            override fun run() {
                progress += 5
                loadingBar.progress = progress
                loadingText.text = "Loading... $progress%"
                if (progress < 100) {
                    handler.postDelayed(this, 60)
                } else {
                    loadingOverlay.visibility = View.GONE
                    menuOverlay.visibility = View.VISIBLE
                }
            }
        }
        handler.postDelayed(runnable, 120)
    }

    private fun buildMenuOverlay(root: FrameLayout) {
        menuOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#7711131A"))
            setPadding(64, 64, 64, 64)
            visibility = View.GONE
        }

        val title = TextView(this).apply {
            text = "SLAP RUNNER 3D"
            textSize = 36f
            setTextColor(Color.parseColor("#FF3B30"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
        }

        menuBestText = TextView(this).apply {
            text = "BEST SCORE: $bestScore"
            textSize = 18f
            setTextColor(Color.parseColor("#FFCA28"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 48)
        }

        val playBtn = makeButton("PLAY", "#E53935") {
            menuOverlay.visibility = View.GONE
            gameOverOverlay.visibility = View.GONE
            hudOverlay.visibility = View.VISIBLE
            beatdownBanner.visibility = View.GONE
            renderer.startNewGame()
        }

        soundToggleBtn = makeButton("SOUND: ON", "#37474F") {
            sound.enabled = !sound.enabled
            soundToggleBtn.text = if (sound.enabled) "SOUND: ON" else "SOUND: OFF"
        }

        val hint = TextView(this).apply {
            text = "Drag LEFT / RIGHT to steer\nSwipe UP to jump over obstacles\nRun near people to SLAP them!"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 44, 0, 0)
        }

        menuOverlay.addView(title)
        menuOverlay.addView(menuBestText)
        menuOverlay.addView(playBtn)
        menuOverlay.addView(soundToggleBtn)
        menuOverlay.addView(hint)
        root.addView(menuOverlay)
    }

    private fun buildHudOverlay(root: FrameLayout) {
        hudOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            setPadding(28, 44, 28, 28)
        }

        // Top-Left Circular Back Button
        val backBtn = TextView(this).apply {
            text = "←"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#88263238"))
            }
            setOnClickListener {
                hudOverlay.visibility = View.GONE
                menuOverlay.visibility = View.VISIBLE
                renderer.returnToMenu()
            }
        }
        hudOverlay.addView(
            backBtn,
            FrameLayout.LayoutParams(108, 108, Gravity.TOP or Gravity.START)
        )

        // Top-Center LEVEL X + Progress Bar
        val levelBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        levelText = TextView(this).apply {
            text = "LEVEL 1"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(5f, 2f, 2f, Color.BLACK)
        }
        levelProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(340, 26).apply { topMargin = 6 }
        }
        levelBox.addView(levelText)
        levelBox.addView(levelProgressBar)
        hudOverlay.addView(
            levelBox,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.CENTER_HORIZONTAL
            ).apply { topMargin = 10 }
        )

        // Top-Right Coin Pill
        val coinPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 10, 14, 10)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#99263238"))
                cornerRadius = 50f
            }
        }
        coinsText = TextView(this).apply {
            text = "0"
            textSize = 20f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 14, 0)
        }
        val coinIcon = TextView(this).apply {
            text = "$"
            textSize = 18f
            setTextColor(Color.parseColor("#B87400"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FFD54F"))
                setStroke(4, Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(62, 62)
        }
        coinPill.addView(coinsText)
        coinPill.addView(coinIcon)
        hudOverlay.addView(
            coinPill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply { topMargin = 10 }
        )

        // Left-Side Vertical Power Bar + Fire Hand Icon
        val powerContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val barTrack = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC37474F"))
                cornerRadius = 18f
                setStroke(4, Color.parseColor("#1A1D24"))
            }
            layoutParams = LinearLayout.LayoutParams(36, powerBarMaxHeightPx)
        }
        powerFillView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFB300"))
                cornerRadius = 14f
            }
        }
        barTrack.addView(
            powerFillView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                90,
                Gravity.BOTTOM
            )
        )
        val fireHand = TextView(this).apply {
            text = "🔥"
            textSize = 26f
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 0)
        }
        powerContainer.addView(barTrack)
        powerContainer.addView(fireHand)
        hudOverlay.addView(
            powerContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL or Gravity.START
            )
        )

        // Comic SLAP! popup
        slapBadgeText = TextView(this).apply {
            text = "SLAP!"
            textSize = 28f
            setTextColor(Color.parseColor("#FFEB3B"))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(26, 10, 26, 10)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E53935"))
                cornerRadius = 24f
                setStroke(4, Color.WHITE)
            }
            visibility = View.GONE
        }
        hudOverlay.addView(
            slapBadgeText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { leftMargin = 140; bottomMargin = 60 }
        )

        // Floating +1 / +2 text
        plusFloatText = TextView(this).apply {
            text = "+1"
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
            visibility = View.GONE
        }
        hudOverlay.addView(
            plusFloatText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or Gravity.TOP
            ).apply { topMargin = 290 }
        )

        // Angry Emoji Bubble
        angryEmojiText = TextView(this).apply {
            text = "😡"
            textSize = 46f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        hudOverlay.addView(
            angryEmojiText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply { rightMargin = 70; bottomMargin = 240 }
        )

        beatdownBanner = TextView(this).apply {
            text = "THE CROWD CAUGHT YOU!"
            textSize = 26f
            setTextColor(Color.parseColor("#FF3B30"))
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(8f, 3f, 3f, Color.BLACK)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        hudOverlay.addView(
            beatdownBanner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        )

        root.addView(hudOverlay)
    }

    private fun buildGameOverOverlay(root: FrameLayout) {
        gameOverOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#CC11131A"))
            setPadding(64, 64, 64, 64)
            visibility = View.GONE
        }

        val title = TextView(this).apply {
            text = "GAME OVER"
            textSize = 38f
            setTextColor(Color.parseColor("#FF3B30"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val sub = TextView(this).apply {
            text = "The angry crowd beat you up!"
            textSize = 16f
            setTextColor(Color.parseColor("#DDDDDD"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 32)
        }

        goScoreText = TextView(this).apply {
            text = "SCORE: 0"
            textSize = 24f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        goSlapsText = TextView(this).apply {
            text = "TOTAL SLAPS: 0"
            textSize = 18f
            setTextColor(Color.parseColor("#FFCA28"))
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 10)
        }

        goBestText = TextView(this).apply {
            text = "BEST SCORE: 0"
            textSize = 18f
            setTextColor(Color.parseColor("#00E676"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 42)
        }

        val retryBtn = makeButton("PLAY AGAIN", "#E53935") {
            gameOverOverlay.visibility = View.GONE
            hudOverlay.visibility = View.VISIBLE
            beatdownBanner.visibility = View.GONE
            renderer.startNewGame()
        }

        val menuBtn = makeButton("MAIN MENU", "#37474F") {
            gameOverOverlay.visibility = View.GONE
            hudOverlay.visibility = View.GONE
            menuOverlay.visibility = View.VISIBLE
            menuBestText.text = "BEST SCORE: $bestScore"
            renderer.returnToMenu()
        }

        gameOverOverlay.addView(title)
        gameOverOverlay.addView(sub)
        gameOverOverlay.addView(goScoreText)
        gameOverOverlay.addView(goSlapsText)
        gameOverOverlay.addView(goBestText)
        gameOverOverlay.addView(retryBtn)
        gameOverOverlay.addView(menuBtn)
        root.addView(gameOverOverlay)
    }

    private fun makeButton(label: String, bgHex: String, onClick: () -> Unit): Button {
        val bg = GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            cornerRadius = 28f
        }
        return Button(this).apply {
            text = label
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = bg
            layoutParams = LinearLayout.LayoutParams(
                540,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 14, 0, 14)
            }
            setPadding(32, 26, 32, 26)
            setOnClickListener { onClick() }
        }
    }

    override fun onHudUpdate(level: Int, progress: Float, coins: Int, power: Float, slaps: Int, chasers: Int) {
        runOnUiThread {
            levelText.text = "LEVEL $level"
            levelProgressBar.progress = (progress * 100f).toInt().coerceIn(0, 100)
            coinsText.text = coins.toString()
            val lp = powerFillView.layoutParams
            lp.height = (power * powerBarMaxHeightPx).toInt().coerceIn(20, powerBarMaxHeightPx)
            powerFillView.layoutParams = lp
        }
    }

    override fun onSlapPopup(badgeText: String, plusText: String) {
        runOnUiThread {
            slapBadgeText.text = badgeText
            slapBadgeText.visibility = View.VISIBLE
            plusFloatText.text = plusText
            plusFloatText.visibility = View.VISIBLE
            angryEmojiText.visibility = View.VISIBLE

            handler.removeCallbacksAndMessages("slap_fx")
            handler.postAtTime({
                slapBadgeText.visibility = View.GONE
                plusFloatText.visibility = View.GONE
                angryEmojiText.visibility = View.GONE
            }, "slap_fx", SystemClock.uptimeMillis() + 550)
        }
    }

    override fun onBeatdownStarted() {
        runOnUiThread {
            beatdownBanner.visibility = View.VISIBLE
        }
    }

    override fun onGameOver(score: Int, slaps: Int, coins: Int, level: Int) {
        runOnUiThread {
            if (score > bestScore) {
                bestScore = score
                getSharedPreferences("slap_runner_prefs", Context.MODE_PRIVATE)
                    .edit().putInt("best_score", bestScore).apply()
            }
            beatdownBanner.visibility = View.GONE
            hudOverlay.visibility = View.GONE
            goScoreText.text = "SCORE: $score  |  LVL $level"
            goSlapsText.text = "SLAPS: $slaps  |  COINS: $coins"
            goBestText.text = "BEST SCORE: $bestScore"
            gameOverOverlay.visibility = View.VISIBLE
        }
    }

    @Suppress("DEPRECATION")
    override fun onVibrate(ms: Long) {
        try {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(ms)
            }
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        glView.onResume()
        renderer.resumeGame()
    }

    override fun onPause() {
        super.onPause()
        renderer.pauseGame()
        glView.onPause()
    }
}
