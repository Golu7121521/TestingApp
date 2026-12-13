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
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.GestureDetector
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
    private lateinit var gestureDetector: GestureDetector

    // UI Overlays
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var loadingBar: ProgressBar
    private lateinit var loadingText: TextView

    private lateinit var menuOverlay: LinearLayout
    private lateinit var menuBestText: TextView
    private lateinit var soundToggleBtn: Button

    private lateinit var hudOverlay: FrameLayout
    private lateinit var scoreText: TextView
    private lateinit var slapsText: TextView
    private lateinit var chasersText: TextView
    private lateinit var comboText: TextView
    private lateinit var popupText: TextView
    private lateinit var beatdownBanner: TextView

    private lateinit var gameOverOverlay: LinearLayout
    private lateinit var goScoreText: TextView
    private lateinit var goSlapsText: TextView
    private lateinit var goBestText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var bestScore = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("slap_runner_prefs", Context.MODE_PRIVATE)
        bestScore = prefs.getInt("best_score", 0)

        sound = SoundEngine()
        renderer = GameRenderer(sound, this)

        val root = FrameLayout(this)

        // 3D OpenGL Surface
        glView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
        root.addView(glView)

        setupGestureControls()
        glView.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        // Build overlays
        buildHudOverlay(root)
        buildMenuOverlay(root)
        buildGameOverOverlay(root)
        buildLoadingOverlay(root)

        setContentView(root)
        startLoadingSequence()
    }

    private fun setupGestureControls() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > abs(dy)) {
                    if (abs(dx) > 60) {
                        if (dx > 0) renderer.moveRight() else renderer.moveLeft()
                        return true
                    }
                } else {
                    if (dy < -60) {
                        renderer.jump()
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun buildLoadingOverlay(root: FrameLayout) {
        loadingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#11131A"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "SLAP RUNNER 3D"
            textSize = 34f
            setTextColor(Color.parseColor("#FF3B30"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Slap everyone. Outrun the crowd!"
            textSize = 15f
            setTextColor(Color.parseColor("#CCCCCC"))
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
                    handler.postDelayed(this, 65)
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
            setBackgroundColor(Color.parseColor("#9911131A"))
            setPadding(64, 64, 64, 64)
            visibility = View.GONE
        }

        val title = TextView(this).apply {
            text = "SLAP RUNNER 3D"
            textSize = 36f
            setTextColor(Color.parseColor("#FF3B30"))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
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
            text = "Swipe LEFT / RIGHT to switch lanes\nSwipe UP to jump over barriers\nRun near people to SLAP them!"
            textSize = 14f
            setTextColor(Color.parseColor("#E0E0E0"))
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
            setPadding(36, 48, 36, 36)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val leftStats = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        scoreText = TextView(this).apply {
            text = "SCORE: 0"
            textSize = 22f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        slapsText = TextView(this).apply {
            text = "SLAPS: 0"
            textSize = 16f
            setTextColor(Color.parseColor("#FFCA28"))
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        chasersText = TextView(this).apply {
            text = "CHASERS: 0"
            textSize = 15f
            setTextColor(Color.parseColor("#FF5252"))
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        leftStats.addView(scoreText)
        leftStats.addView(slapsText)
        leftStats.addView(chasersText)

        comboText = TextView(this).apply {
            text = ""
            textSize = 20f
            setTextColor(Color.parseColor("#00E676"))
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }

        topBar.addView(leftStats)
        topBar.addView(comboText)

        hudOverlay.addView(
            topBar,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        )

        popupText = TextView(this).apply {
            text = ""
            textSize = 28f
            setTextColor(Color.parseColor("#FFEB3B"))
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(6f, 2f, 2f, Color.BLACK)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        hudOverlay.addView(
            popupText,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or Gravity.TOP
            ).apply { topMargin = 220 }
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
            cornerRadius = 24f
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

    override fun onHudUpdate(score: Int, slaps: Int, chasers: Int, combo: Int) {
        runOnUiThread {
            scoreText.text = "SCORE: $score"
            slapsText.text = "SLAPS: $slaps"
            chasersText.text = "CHASERS: $chasers"
            comboText.text = if (combo > 1) "COMBO x$combo" else ""
        }
    }

    override fun onSlapPopup(text: String) {
        runOnUiThread {
            popupText.text = text
            popupText.visibility = View.VISIBLE
            handler.removeCallbacksAndMessages("popup")
            handler.postAtTime({
                popupText.visibility = View.GONE
            }, "popup", android.os.SystemClock.uptimeMillis() + 650)
        }
    }

    override fun onBeatdownStarted() {
        runOnUiThread {
            beatdownBanner.visibility = View.VISIBLE
        }
    }

    override fun onGameOver(score: Int, slaps: Int, chasers: Int) {
        runOnUiThread {
            if (score > bestScore) {
                bestScore = score
                getSharedPreferences("slap_runner_prefs", Context.MODE_PRIVATE)
                    .edit().putInt("best_score", bestScore).apply()
            }
            beatdownBanner.visibility = View.GONE
            hudOverlay.visibility = View.GONE
            goScoreText.text = "SCORE: $score"
            goSlapsText.text = "TOTAL SLAPS: $slaps"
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
